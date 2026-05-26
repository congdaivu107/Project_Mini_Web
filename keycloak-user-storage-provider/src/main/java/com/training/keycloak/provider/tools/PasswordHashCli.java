package com.training.keycloak.provider.tools;

import com.training.keycloak.provider.util.PasswordUtil;

public final class PasswordHashCli {

    private PasswordHashCli() {
    }

    public static void main(String[] args) {
        if (args.length == 1 && args[0] != null && !args[0].isBlank()) {
            System.out.println(PasswordUtil.encode(args[0]));
            return;
        }

        if (args.length == 2 && args[0] != null && args[1] != null) {
            System.out.println(PasswordUtil.matches(args[0], args[1]));
            return;
        }

        System.err.println("Usage: java ... PasswordHashCli <raw-password>");
        System.err.println("   or: java ... PasswordHashCli <raw-password> <bcrypt-hash>");
        System.exit(1);
    }
}
