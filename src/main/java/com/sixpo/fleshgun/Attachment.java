package com.sixpo.fleshgun;

/** Every attachment and its stats. Multipliers: 1 = unchanged. Tune them here. */
public enum Attachment {
    //            slot      spreadX spreadY damage speed reload recoil extraPellets
    FANG_CHOKE   (Slot.CHOKE,  0.40f, 0.40f, 1.00f, 1.10f, 1.00f, 1.00f, 0),
    MAW_CHOKE    (Slot.CHOKE,  1.90f, 1.90f, 0.95f, 0.95f, 1.00f, 1.20f, 3),
    JAW_CHOKE    (Slot.CHOKE,  2.40f, 0.30f, 1.00f, 1.00f, 1.00f, 1.00f, 1),
    SPINE_BARREL (Slot.BARREL, 0.75f, 0.75f, 1.10f, 1.35f, 1.20f, 0.85f, 0),
    STUMP_BARREL (Slot.BARREL, 1.50f, 1.50f, 1.25f, 0.80f, 0.75f, 1.45f, 0),
    MEAT_LOBBER  (Slot.UNDER,  1.00f, 1.00f, 1.00f, 1.00f, 1.00f, 1.00f, 0),
    SINEW_STOCK  (Slot.STOCK,  0.90f, 0.90f, 1.00f, 1.00f, 0.90f, 0.40f, 0),
    WATCHER_EYE  (Slot.SIGHT,  1.00f, 1.00f, 1.00f, 1.00f, 1.00f, 1.00f, 0);

    public enum Slot { CHOKE, BARREL, UNDER, STOCK, SIGHT }

    public final Slot slot;
    public final float spreadX, spreadY, damage, speed, reload, recoil;
    public final int pellets;

    Attachment(Slot slot, float spreadX, float spreadY, float damage, float speed, float reload, float recoil, int pellets) {
        this.slot = slot;
        this.spreadX = spreadX;
        this.spreadY = spreadY;
        this.damage = damage;
        this.speed = speed;
        this.reload = reload;
        this.recoil = recoil;
        this.pellets = pellets;
    }

    public String id() { return name().toLowerCase(java.util.Locale.ROOT); }

    public static Attachment byId(String id) {
        for (Attachment a : values()) if (a.id().equals(id)) return a;
        return null;
    }
}
