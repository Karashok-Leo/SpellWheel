package karashokleo.spell_wheel;

public record SpellHudLayout(
    int centerX,
    int bottomRowY,
    int rows,
    int stepY,
    int labelWidth,
    int base,
    int firstExtraRow,
    int extraRows
)
{
    public static final int CELL = 20;
    public static final int ROW_HEIGHT = 22;
    private static final int EDGE = 5;
    private static final int HOTBAR_GAP = 5;

    public static SpellHudLayout create(int width, int height, int count, boolean leftOffHand, boolean wheelMode)
    {
        int right = width / 2 - 91 - (leftOffHand ? 29 : 0) - HOTBAR_GAP;
        int fitting = (right - EDGE - 2) / CELL;
        int capacity = Math.max(1, Math.min(4, fitting));
        int rows = (count + capacity - 1) / capacity;
        int base = count / rows;
        int extra = count % rows;
        // Assign the extra slots to a centered band of rows, breaking a center tie toward the bottom.
        int firstExtra = (rows - extra + 1) / 2;
        // Center in the free side lane; above the vanilla HUD if even one slot cannot fit there.
        int center = fitting < 1 ? EDGE + rowWidth(1) / 2 : (EDGE + right) / 2;
        int y = height - ROW_HEIGHT - (fitting < 1 ? 51 : 0);
        int labelWidth = 2 * Math.min(center - EDGE, (fitting < 1 ? width - EDGE : right) - center);
        return new SpellHudLayout(
            center,
            y,
            rows,
            wheelMode ? ROW_HEIGHT + 1 : ROW_HEIGHT + 12,
            labelWidth,
            base,
            firstExtra,
            extra
        );
    }

    public int slots(int row)
    {
        return base + (row >= firstExtraRow && row < firstExtraRow + extraRows ? 1 : 0);
    }

    public int rowX(int row)
    {
        return centerX - rowWidth(slots(row)) / 2;
    }

    public int rowY(int row)
    {
        return top() + row * stepY;
    }

    public int top()
    {
        return bottomRowY - (rows - 1) * stepY;
    }

    public int width()
    {
        return rowWidth(base + (extraRows > 0 ? 1 : 0));
    }

    public int left()
    {
        return centerX - width() / 2;
    }

    private static int rowWidth(int slots)
    {
        return slots * CELL + 2;
    }
}
