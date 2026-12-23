package gloom.engine;

/**
 * Façon de dessiner un objet : une seule image ({@link #SHAPE_1}), une seule image à l'échelle de
 * l'objet ({@link #SHAPE_1SC}, morceaux de corps), ou huit directions ({@link #SHAPE_8}).
 * {@link #NONE} (dragon mort) est dessiné comme {@link #SHAPE_1}.
 */
public enum Draw {
    NONE(0), SHAPE_1(1), SHAPE_1SC(2), SHAPE_8(8);

    /** Numéro d'origine (traces). */
    public final int id;

    Draw(int id) {
        this.id = id;
    }
}
