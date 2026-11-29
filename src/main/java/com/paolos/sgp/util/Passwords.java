package com.paolos.sgp.util;

/** Validador de complejidad de contraseñas (CUS-10): mínimo 8 caracteres, mayúscula, minúscula, dígito y símbolo. */
public final class Passwords {
    private Passwords() {}

    public static String validar(String p) {
        if (p == null || p.length() < 8) {
            return "La contraseña debe tener al menos 8 caracteres";
        }
        boolean may = false, min = false, num = false, sim = false;
        for (char c : p.toCharArray()) {
            if (Character.isUpperCase(c)) may = true;
            else if (Character.isLowerCase(c)) min = true;
            else if (Character.isDigit(c)) num = true;
            else if (!Character.isWhitespace(c)) sim = true;
        }
        if (!(may && min && num && sim)) {
            return "La contraseña debe incluir mayúscula, minúscula, número y un símbolo";
        }
        return null;
    }
}
