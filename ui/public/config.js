// Where the browser finds Keycloak. The API is called through the same host (nginx forwards /api to the gateway).
window.APP_CONFIG = {
    keycloakUrl: 'http://localhost:8180',
    realm: 'music',
    clientId: 'music-ui',
    apiBase: '/api',
    // Grafana dashboard "Logs by Trace ID": the log of a request links to it with the trace id of the gateway
    grafanaUrl: 'http://localhost:3000'
};
