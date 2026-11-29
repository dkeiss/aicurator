import {defineConfig} from "vite";
import react from "@vitejs/plugin-react";

// Port 3000 is part of the test contract (taxi-share.frontend.url) and the backend CORS allow-list.
export default defineConfig({
    plugins: [react()],
    server: {port: 3000, strictPort: true, host: true},
    preview: {port: 3000, strictPort: true, host: true},
});
