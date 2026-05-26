package com.training.keycloak.provider.provider;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Stream;

import org.keycloak.component.ComponentModel;
import org.keycloak.models.KeycloakSession;
import org.keycloak.models.RealmModel;
import org.keycloak.models.RoleModel;
import org.keycloak.models.UserModel;
import org.keycloak.storage.StorageId;
import org.keycloak.storage.adapter.AbstractUserAdapterFederatedStorage;

import com.training.keycloak.provider.entity.UserEntity;

public class CustomUserAdapter extends AbstractUserAdapterFederatedStorage {

    private final UserEntity user;
    private final String keycloakId;

    public CustomUserAdapter(KeycloakSession session, RealmModel realm, ComponentModel model, UserEntity user) {
        super(session, realm, model);
        this.user = user;
        this.keycloakId = StorageId.keycloakId(model, user.getId().toString());
    }

    @Override
    public String getId() {
        return keycloakId;
    }

    @Override
    public String getUsername() {
        return user.getUsername();
    }

    @Override
    public void setUsername(String username) {
        throw new UnsupportedOperationException("Username is managed by the external PostgreSQL user store");
    }

    @Override
    public String getEmail() {
        return user.getEmail();
    }

    @Override
    public String getFirstName() {
        return user.getFirstName();
    }

    @Override
    public String getLastName() {
        return user.getLastName();
    }

    @Override
    public boolean isEnabled() {
        return user.isEnabled();
    }

    @Override
    public boolean isEmailVerified() {
        return user.isEmailVerified();
    }

    @Override
    public String getFirstAttribute(String name) {
        return switch (name) {
            case UserModel.USERNAME -> getUsername();
            case UserModel.EMAIL -> getEmail();
            case UserModel.FIRST_NAME -> getFirstName();
            case UserModel.LAST_NAME -> getLastName();
            case UserModel.EMAIL_VERIFIED -> Boolean.toString(isEmailVerified());
            case UserModel.ENABLED -> Boolean.toString(isEnabled());
            default -> null;
        };
    }

    @Override
    public Map<String, List<String>> getAttributes() {
        Map<String, List<String>> attributes = new LinkedHashMap<>();
        putAttribute(attributes, UserModel.USERNAME, getUsername());
        putAttribute(attributes, UserModel.EMAIL, getEmail());
        putAttribute(attributes, UserModel.FIRST_NAME, getFirstName());
        putAttribute(attributes, UserModel.LAST_NAME, getLastName());
        putAttribute(attributes, UserModel.EMAIL_VERIFIED, Boolean.toString(isEmailVerified()));
        putAttribute(attributes, UserModel.ENABLED, Boolean.toString(isEnabled()));
        return attributes;
    }

    @Override
    public Stream<String> getAttributeStream(String name) {
        String value = getFirstAttribute(name);
        return value == null ? Stream.empty() : Stream.of(value);
    }

    @Override
    public Stream<RoleModel> getRoleMappingsStream() {
        return user.getRoles()
                .stream()
                .map(realm::getRole)
                .filter(Objects::nonNull);
    }

    @Override
    public Stream<String> getRequiredActionsStream() {
        return Stream.empty();
    }

    @Override
    public void addRequiredAction(String action) {
    }

    @Override
    public void removeRequiredAction(String action) {
    }

    private void putAttribute(Map<String, List<String>> attributes, String name, String value) {
        if (value != null && !value.isBlank()) {
            attributes.put(name, List.of(value));
        }
    }
}
