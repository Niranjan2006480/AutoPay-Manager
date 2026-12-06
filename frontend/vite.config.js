import { defineConfig } from "vite";
import react from "@vitejs/plugin-react";

// Vite runs the React dev server on port 5173 (matching CorsConfig in Spring Boot).
export default defineConfig({
  plugins: [react()],
  server: {
    port: 5173,
    strictPort: true,
  },
  test: {
    environment: "jsdom",
    setupFiles: "./src/test/setup.js",
  },
});
