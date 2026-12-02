// Where the browser finds Keycloak. The API is called through the same host (nginx forwards /api to the gateway).
window.APP_CONFIG = {
    keycloakUrl: 'http://localhost:8180',
    realm: 'music',
    clientId: 'music-ui',
    apiBase: '/api'
};
