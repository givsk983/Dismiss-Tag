package io.github.appprivacyprofile;

import android.content.SharedPreferences;

import java.util.Map;

final class SystemCellProfile {
    static final String PREFERENCES = "system_cell";
    static final String ENABLED = "enabled";
    static final String LINKED = "linked_to_system_location";

    final String mcc;
    final String mnc;
    final int ci;
    final int tac;
    final int pci;
    final int earfcn;

    SystemCellProfile(String mcc, String mnc, int ci, int tac, int pci, int earfcn) {
        if (!mcc.matches("[0-9]{3}") || mcc.equals("000")) {
            throw new IllegalArgumentException("MCC 请输入三位数字（001–999）。");
        }
        if (!mnc.matches("[0-9]{2,3}")) throw new IllegalArgumentException("MNC 请输入两位或三位数字。");
        this.mcc = mcc;
        this.mnc = mnc;
        this.ci = number(ci, "CI", 268435455);
        this.tac = number(tac, "TAC", 65535);
        this.pci = pci == Integer.MAX_VALUE ? pci : number(pci, "PCI", 503);
        this.earfcn = earfcn == Integer.MAX_VALUE ? earfcn : number(earfcn, "EARFCN", 262143);
    }

    static SystemCellProfile active(Map<String, ?> values) {
        if (!Profile.flag(values, LINKED) || !Profile.flag(values, ENABLED)) return null;
        return new SystemCellProfile(Profile.string(values, "MCC"), Profile.string(values, "MNC"),
                Integer.parseInt(Profile.string(values, "CI")), Integer.parseInt(Profile.string(values, "TAC")),
                optional(values, "PCI"), optional(values, "EARFCN"));
    }

    void write(SharedPreferences.Editor editor) {
        editor.putString("MCC", mcc).putString("MNC", mnc).putString("CI", Integer.toString(ci))
                .putString("TAC", Integer.toString(tac)).putString("PCI", optionalValue(pci))
                .putString("EARFCN", optionalValue(earfcn)).putBoolean(LINKED, true).putBoolean(ENABLED, true);
    }

    private static int number(int value, String label, int max) {
        if (value >= 0 && value <= max) return value;
        throw new IllegalArgumentException(label + " 请输入 0–" + max + " 之间的整数。");
    }

    private static int optional(Map<String, ?> values, String key) {
        String value = Profile.string(values, key);
        return value.isEmpty() ? Integer.MAX_VALUE : Integer.parseInt(value);
    }

    private static String optionalValue(int value) {
        return value == Integer.MAX_VALUE ? "" : Integer.toString(value);
    }
}
