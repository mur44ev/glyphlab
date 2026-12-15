package dev.mur4ev.glyphmatrix;

/**
 * Common interface for all 12 Glyph Matrix effects (4 Idle, 4 Interactive, 4 Cats).
 */
public interface GlyphEffect {
    String id();
    String title();
    String subtitle();

    void reset();
    void step(float dtSec, long nowMs, PhoneStatus status);

    default void onButtonDown() {}
    default void onButtonUp() {}
    default void onLongPress() {}

    void render(MatrixCanvas canvas, PhoneStatus status, boolean aodMode);
}
