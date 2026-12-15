package dev.mur4ev.glyphmatrix;

public final class IdleToyService extends BaseToyService {
    public IdleToyService() {
        super(Prefs.SLOT_IDLE);
    }

    @Override
    protected GlyphEffect createEffect(int index) {
        return IdleEffects.create(index);
    }
}
