package dev.mur4ev.glyphmatrix;

public final class CatToyService extends BaseToyService {
    public CatToyService() {
        super(Prefs.SLOT_CAT);
    }

    @Override
    protected GlyphEffect createEffect(int index) {
        return CatEffects.create(index);
    }
}
