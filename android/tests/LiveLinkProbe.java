package com.mistfall.legaia;

// Run only with the synthetic libretro fixture described in COMPANION.md.
public final class LiveLinkProbe {
    public static void main(String[] args) {
        String response = LiveParty.poll();
        System.out.println(response);
        if (args[0].equals("Other")) {
            if (!response.equals("wrongGame")) throw new AssertionError("Unexpected title");
        } else if (args[0].equals("Legaia-Battle")) {
            if (!response.contains("\"battle\":true")
                    || !response.contains("\"hero\":\"Noa\",\"level\":13,\"hp\":88")
                    || !response.contains("\"ap\":67")
                    || !response.contains("\"enemies\":[{\"hp\":85,\"maxHp\":108},{\"hp\":84,\"maxHp\":109}]"))
                throw new AssertionError("Battle mismatch");
        } else if (!response.contains("\"battle\":false")
                || !response.contains("\"gold\":3456")
                || !response.contains("\"hero\":\"Vahn\",\"level\":12,\"hp\":400")
                || !response.contains("\"enemies\":[]")) {
            throw new AssertionError("Field mismatch");
        }
    }
}
