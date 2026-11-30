import axiosClient from "./axiosClient";
import ApiError from "../utils/ApiError";

const responseGateway = {
    async executeRequest(config) {
        try {
            const response = await axiosClient(config);

            const responseData = response.data;

            return {
                success: true,
                message: responseData?.message ?? "Request successful",
                data: responseData?.data ?? null,
                status: response.status,
            };

        } catch (error) {
            const status = error.response?.status;
            const responseData = error.response?.data;
            let message;
            let code = responseData?.code;

            if (error.code === "ECONNABORTED" || error.code === "ETIMEDOUT") {
                message = "The service is taking too long to respond. Please try again later.";
                code = "TIMEOUT";
            } else if (status === 429) {
                message =
                    responseData?.message ||
                    "Too many requests. Please wait a moment before trying again.";
                code = code || "RATE_LIMITED";
            } else if (status >= 500) {
                message = "The service is temporarily unavailable. Please try again later.";
                code = code || "SERVICE_UNAVAILABLE";
            } else if (error.response) {
                message =
                    responseData?.message ||
                    responseData?.error ||
                    "Something went wrong";
            } else if (error.request) {
                message = "Unable to connect to the service. Check your connection and try again.";
                code = "NETWORK_ERROR";
            } else {
                message = error.message || "Unexpected error occurred";
                code = code || "UNKNOWN_ERROR";
            }

            const apiError = new ApiError({
                message,
                status,
                code,
                data: responseData,
            });

            return {
                success: false,
                message: apiError.message,
                data: null,
                status: apiError.status,
                error: apiError,
            };
        }
    },

    get(url, config = {}) {
        return this.executeRequest({
            ...config,
            method: "GET",
            url,
        });
    },

    post(url, data, config = {}) {
        return this.executeRequest({
            ...config,
            method: "POST",
            url,
            data,
        });
    },

    put(url, data, config = {}) {
        return this.executeRequest({
            ...config,
            method: "PUT",
            url,
            data,
        });
    },

    delete(url, config = {}) {
        return this.executeRequest({
            ...config,
            method: "DELETE",
            url,
        });
    },
};

export default responseGateway;