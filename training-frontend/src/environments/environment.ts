export const environment = {
  production: false,
  apiBaseUrl: 'http://localhost:8081/api',
  keycloak: {
    tokenEndpoint: 'http://localhost:8080/realms/training-realm/protocol/openid-connect/token',
    clientId: 'angular-frontend'
  },
  authStoragePrefix: 'training_auth'
};

