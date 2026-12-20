package pl.astra.client.runtime;

/** Wspólne tokeny wizualne wyprowadzone z bieżącego interfejsu launchera Astra. */
public final class AstraTheme {
    public static final int BACKDROP = 0x99070a0a;
    public static final int PANEL = 0xf60e1013;
    public static final int SIDEBAR = 0xff0b0c0e;
    public static final int SURFACE = 0xff16191d;
    public static final int SURFACE_RAISED = 0xff22262c;
    public static final int SURFACE_HOVER = 0xff292d34;
    public static final int SURFACE_SELECTED = 0x26f07a1c;
    public static final int BORDER = 0x1effffff;
    public static final int BORDER_HOVER = 0x38ffffff;
    public static final int BORDER_FOCUS = 0x60ffffff;
    public static final int TEXT = 0xfff2f4f7;
    public static final int TEXT_SECONDARY = 0xffb4bcc7;
    public static final int TEXT_MUTED = 0xff8d96a3;
    public static final int TEXT_QUIET = 0xff656e7b;
    public static final int ACCENT = 0xfff07a1c;
    public static final int ACCENT_BRIGHT = 0xffffb066;
    public static final int ACCENT_SOFT = 0x1ae87924;
    public static final int ACCENT_BORDER = 0x40e87924;
    public static final int SUCCESS = 0xff2fcf5a;
    public static final int BLUE = 0xff4c91ef;
    public static final int DANGER = 0xffc87878;
    public static final int DIVIDER = 0x12ffffff;

    public static final int SPACE_1 = 4;
    public static final int SPACE_2 = 8;
    public static final int SPACE_3 = 12;
    public static final int SPACE_4 = 16;
    public static final int SPACE_5 = 20;
    public static final int SPACE_6 = 24;

    public static final int RADIUS_SMALL = 4;
    public static final int RADIUS_CONTROL = 6;
    public static final int RADIUS_CARD = 8;
    public static final int RADIUS_PANEL = 12;

    // These custom fonts are bundled in assets/astra/font. Their providers include
    // Minecraft's Unicode font as a fallback for glyphs Inter does not contain.
    public static final String FONT_REGULAR = "astra:astra";
    public static final String FONT_MEDIUM = "astra:astra_medium";

    private AstraTheme() {
    }
}
