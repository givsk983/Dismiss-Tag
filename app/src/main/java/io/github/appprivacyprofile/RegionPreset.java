package io.github.appprivacyprofile;

enum RegionPreset {
    US(CarrierProfile.US, "en-US", "America/New_York"),
    JP(CarrierProfile.JP, "ja-JP", "Asia/Tokyo"),
    TW(CarrierProfile.TW, "zh-Hant-TW", "Asia/Taipei"),
    HK(CarrierProfile.HK, "zh-Hant-HK", "Asia/Hong_Kong"),
    SINGAPORE(CarrierProfile.SG, "en-SG", "Asia/Singapore"),
    BANGKOK(CarrierProfile.TH, "th-TH", "Asia/Bangkok"),
    KUALA_LUMPUR(CarrierProfile.MY, "ms-MY", "Asia/Kuala_Lumpur"),
    JAKARTA(CarrierProfile.ID, "id-ID", "Asia/Jakarta"),
    DENPASAR(CarrierProfile.ID, "id-ID", "Asia/Makassar"),
    MANILA(CarrierProfile.PH, "en-PH", "Asia/Manila"),
    HO_CHI_MINH_CITY(CarrierProfile.VN, "vi-VN", "Asia/Ho_Chi_Minh"),
    PHNOM_PENH(CarrierProfile.KH, "km-KH", "Asia/Phnom_Penh");

    final CarrierProfile carrier;
    final String language;
    final String timeZone;

    RegionPreset(CarrierProfile carrier, String language, String timeZone) {
        this.carrier = carrier;
        this.language = language;
        this.timeZone = timeZone;
    }

    String label() {
        return carrier.region + " · " + carrier.name + " · " + timeZone;
    }
}
