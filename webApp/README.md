# ApplyProof Web App

The web client for [ApplyProof](../README.md). It lets you view your job application records from a browser.

> **Status:** planned. Nothing here is implemented yet.

## What it does

- Show the same application records that sync from the mobile app.
- Talk to the [ApplyProof API](../backend/README.md) over HTTPS.

Proof images are not available on the web. They live only on the device where they were captured.

## Tech Stack

| Layer | Technology |
|---|---|
| Framework | React |
| Language | TypeScript |
| Backend | [ApplyProof API](../backend/README.md) |

The framework and tooling are a starting assumption and can change.

## Prerequisites

- Node.js 20 or newer

## Getting Started

```bash
# from the webApp directory
npm install
npm run dev
```

Set the backend address:

| Variable | Description |
|---|---|
| `VITE_API_BASE_URL` | Base URL of the backend API (assumes a Vite setup) |

## Docker

From the `webApp` directory, build the image with the URL that browsers should use to reach the API gateway:

```bash
docker build --build-arg VITE_API_BASE_URL=http://localhost:4004 -t applyproof-web:latest .
```

Run the container:

```bash
docker run --name applyproof-web -d --restart unless-stopped -p 8080:8080 applyproof-web:latest
```

Open [http://localhost:8080](http://localhost:8080). The container serves the production Vite build through Nginx on port `8080`; `/health` is its health-check endpoint.

After changing the web app, rebuild the image and replace the existing container so it uses the new image:

```bash
docker build --pull --no-cache --build-arg VITE_API_BASE_URL=http://localhost:4004 -t applyproof-web:latest .
docker rm -f applyproof-web
docker run --name applyproof-web -d --restart unless-stopped -p 8080:8080 applyproof-web:latest
```

The Nginx configuration disables caching for the app entry point so browsers fetch the current bundle after a deployment. Hashed assets remain cacheable.

For deployment, replace `http://localhost:4004` with the externally reachable HTTPS API URL. Vite embeds this value at image-build time, so rebuild the image if the API URL changes.

## Tests

```bash
npm test
```

## Related

- [Backend](../backend/README.md)
- [Mobile app](../mobileApp/README.md)