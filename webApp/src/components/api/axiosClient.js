import axios from "axios";
import API_ENDPOINTS from "./endpoints";
import { AUTH_SESSION_EXPIRED_EVENT } from "./authSessionEvents";

const axiosClient = axios.create({
    baseURL: import.meta.env.VITE_API_BASE_URL,
    timeout: 15000,
    withCredentials: true,
    headers: {
        "Content-Type": "application/json",
        Accept: "application/json",
    },
});

let refreshRequest = null;

axiosClient.interceptors.response.use(
    (response) => response,
    async (error) => {
        const request = error.config;
        const requestUrl = request?.url ?? "";
        const isAuthRequest = requestUrl.includes("/api/v1/auth/");

        if (
            error.response?.status === 401 &&
            request?._retry &&
            !isAuthRequest
        ) {
            window.dispatchEvent(new Event(AUTH_SESSION_EXPIRED_EVENT));
        }

        if (
            error.response?.status !== 401 ||
            !request ||
            request._retry ||
            isAuthRequest
        ) {
            return Promise.reject(error);
        }

        request._retry = true;

        try {
            if (!refreshRequest) {
                refreshRequest = axiosClient
                    .post(API_ENDPOINTS.AUTH.REFRESH)
                    .finally(() => {
                        refreshRequest = null;
                    });
            }

            await refreshRequest;
            return axiosClient(request);
        } catch (refreshError) {
            if ([401, 403].includes(refreshError.response?.status)) {
                window.dispatchEvent(new Event(AUTH_SESSION_EXPIRED_EVENT));
            }
            return Promise.reject(refreshError);
        }
    }
);

export default axiosClient;