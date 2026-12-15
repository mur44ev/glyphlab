package dev.mur4ev.glyphmatrix;

public final class InteractiveToyService extends BaseToyService {
    public InteractiveToyService() {
        super(Prefs.SLOT_INTERACTIVE);
    }

    @Override
    protected GlyphEffect createEffect(int index) {
        return InteractiveEffects.create(index);
    }
}
