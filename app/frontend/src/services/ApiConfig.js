// Backend base URL, baked in at build time (Docker build arg VITE_API_URL); default matches the local backend.
export const API_BASE_URL = import.meta.env.VITE_API_URL || "http://localhost:8080";
