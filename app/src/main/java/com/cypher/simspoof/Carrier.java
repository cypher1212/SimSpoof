package com.cypher.simspoof;

import java.util.Random;

public enum Carrier {
    AIRTEL("Airtel", "40445", new String[]{"70", "91", "96", "97", "98", "99"}),
    JIO("Jio", "40570", new String[]{"70", "79", "80", "85", "90", "99"}),
    VI("Vi India", "40420", new String[]{"70", "90", "91", "98", "99"}),
    BSNL("BSNL", "40438", new String[]{"84", "94", "943"});

    public final String label;
    public final String mccMnc;
    private final String[] prefixes;

    Carrier(String label, String mccMnc, String[] prefixes) {
        this.label = label;
        this.mccMnc = mccMnc;
        this.prefixes = prefixes;
    }

    public String randomNumber() {
        Random r = new Random();
        String p = prefixes[r.nextInt(prefixes.length)];
        StringBuilder sb = new StringBuilder("+91").append(p);
        while (sb.length() < 13) sb.append(r.nextInt(10));
        return sb.toString();
    }

    public static Carrier byKey(String k) {
        for (Carrier c : values()) if (c.name().equals(k)) return c;
        return null;
    }
}
