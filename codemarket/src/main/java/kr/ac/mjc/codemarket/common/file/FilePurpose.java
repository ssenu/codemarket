package kr.ac.mjc.codemarket.common.file;

public enum FilePurpose {
    SCREENSHOT(true, true, false, 5),
    AVATAR(true, true, false, 5),
    PRODUCT(false, false, true, 500),
    CHAT(false, false, false, 100),
    DELIVERY(false, false, false, 100);

    private final boolean publicFile;
    private final boolean imageOnly;
    private final boolean sellerOnly;
    private final int maxMegabytes;

    FilePurpose(boolean publicFile, boolean imageOnly, boolean sellerOnly, int maxMegabytes) {
        this.publicFile = publicFile;
        this.imageOnly = imageOnly;
        this.sellerOnly = sellerOnly;
        this.maxMegabytes = maxMegabytes;
    }

    public boolean isPublicFile() {
        return publicFile;
    }

    public boolean isImageOnly() {
        return imageOnly;
    }

    public boolean isSellerOnly() {
        return sellerOnly;
    }

    public int getMaxMegabytes() {
        return maxMegabytes;
    }

    public long getMaxBytes() {
        return maxMegabytes * 1024L * 1024L;
    }
}
