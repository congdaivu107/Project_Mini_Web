export const environment = {
  production: true,
  apiBaseUrl: '/api',
  keycloak: {
    tokenEndpoint: '/realms/training-realm/protocol/openid-connect/token',
    clientId: 'angular-frontend'
  },
  authStoragePrefix: 'training_auth'
};

