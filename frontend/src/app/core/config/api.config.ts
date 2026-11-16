/**
 * Base URL of the Spring Boot API.
 *
 * It is a RELATIVE path on purpose:
 *  - in development, `ng serve` forwards /api/* to http://localhost:8080 (see proxy.conf.json)
 *  - in Docker, nginx forwards /api/* to the backend container (see frontend/nginx.conf)
 * So the browser always talks to one origin and the same build works everywhere.
 */
export const API_BASE_URL = '/api';
