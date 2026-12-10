package vn.stu.mvp.asset;

/** Tình trạng khi thu hồi: tốt (về kho), hỏng, mất. */
public enum ReturnCondition {
    GOOD, BROKEN, LOST;

    public AssetStatus toStatus() {
        return switch (this) {
            case GOOD -> AssetStatus.AVAILABLE;
            case BROKEN -> AssetStatus.BROKEN;
            case LOST -> AssetStatus.LOST;
        };
    }
}
