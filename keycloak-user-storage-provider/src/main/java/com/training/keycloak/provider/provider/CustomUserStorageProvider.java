package com.training.keycloak.provider.provider;

import org.jboss.logging.Logger;
import org.keycloak.component.ComponentModel;
import org.keycloak.credential.CredentialInput;
import org.keycloak.credential.CredentialInputValidator;
import org.keycloak.models.KeycloakSession;
import org.keycloak.models.RealmModel;
import org.keycloak.models.UserCredentialModel;
import org.keycloak.models.UserModel;
import org.keycloak.models.credential.PasswordCredentialModel;
import org.keycloak.storage.StorageId;
import org.keycloak.storage.UserStorageProvider;
import org.keycloak.storage.user.UserLookupProvider;

import com.training.keycloak.provider.entity.UserEntity;
import com.training.keycloak.provider.repository.UserRepository;
import com.training.keycloak.provider.service.UserValidationService;

public class CustomUserStorageProvider implements UserStorageProvider, UserLookupProvider, CredentialInputValidator {

    private static final Logger LOG = Logger.getLogger(CustomUserStorageProvider.class);

    private final KeycloakSession session;
    private final ComponentModel model;
    private final UserRepository userRepository;
    private final UserValidationService userValidationService;

    public CustomUserStorageProvider(KeycloakSession session, ComponentModel model) {
        this.session = session;
        this.model = model;
        this.userRepository = new UserRepository();
        this.userValidationService = new UserValidationService(userRepository);
    }

    @Override
    public void close() {
    }

    @Override
    public UserModel getUserById(RealmModel realm, String id) {
        String externalId = StorageId.externalId(id);
        try {
            return userRepository.findById(Long.parseLong(externalId))
                    .map(user -> toUserModel(realm, user))
                    .orElse(null);
        } catch (NumberFormatException ex) {
            LOG.debugf("Invalid external user id received from Keycloak: %s", externalId);
            return null;
        }
    }

    @Override
    public UserModel getUserByUsername(RealmModel realm, String username) {
        return userRepository.findByUsername(username)
                .map(user -> toUserModel(realm, user))
                .orElse(null);
    }

    @Override
    public UserModel getUserByEmail(RealmModel realm, String email) {
        return userRepository.findByEmail(email)
                .map(user -> toUserModel(realm, user))
                .orElse(null);
    }

    @Override
    public boolean supportsCredentialType(String credentialType) {
        return PasswordCredentialModel.TYPE.equals(credentialType);
    }

        @Override
    public boolean isConfiguredFor(
            RealmModel realm,
            UserModel user,
            String credentialType
    ) {
        return PasswordCredentialModel.TYPE.equals(credentialType)
                && user != null
                && user.isEnabled();
    }

    @Override
public boolean isValid(
        RealmModel realm,
        UserModel user,
        CredentialInput credentialInput
) {

    if (credentialInput == null
            || credentialInput.getChallengeResponse() == null) {
        return false;
    }

    if (!supportsCredentialType(credentialInput.getType())
            || !(credentialInput instanceof UserCredentialModel credential)) {
        return false;
    }

    return userValidationService.validatePassword(
            user.getUsername(),
            credential.getChallengeResponse()
    );
}

    private UserModel toUserModel(RealmModel realm, UserEntity user) {
        return new CustomUserAdapter(session, realm, model, user);
    }
}

