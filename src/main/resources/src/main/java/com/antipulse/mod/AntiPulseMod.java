    public static class ViewModel extends Module {
        public final NumSet x = new NumSet("X", 0.0, -0.8, 0.8, 0.05);
        public final NumSet y = new NumSet("Y", 0.0, -0.8, 0.8, 0.05);
        public final NumSet z = new NumSet("Z", 0.0, -0.8, 0.8, 0.05);
        public final NumSet scale = new NumSet("Scale", 1.0, 0.3, 1.5, 0.05);
        public ViewModel() { super("ViewModel", Category.CAMERA); add(x, y, z, scale); }
    }

    public static class SwingAnimations extends Module {
        public final ModeSet style = new ModeSet("Style", "Smooth", "1.7", "Spin", "Wave");
        public SwingAnimations() { super("SwingAnimations", Category.CAMERA); add(style); }
    }

    public static class BlockOverlay extends Module {
        public final BoolSet fill = new BoolSet("Fill", true);
        public BlockOverlay() { super("BlockOverlay", Category.WORLD); add(fill); }
    }

    public static class Wings extends Module {
        public final NumSet scale = new NumSet("Scale", 1.0, 0.5, 1.5, 0.1);
        public Wings() { super("Wings", Category.COSMETICS); add(scale); }
    }
