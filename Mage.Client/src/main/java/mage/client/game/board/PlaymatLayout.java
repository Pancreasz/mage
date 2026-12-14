package mage.client.game.board;

import java.awt.Dimension;
import java.awt.Rectangle;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * Geometry of a playmat seat (pure function, no Swing state).
 * <p>
 * Landscape seats (width >= height): the battlefield on the left, a zone column on the right with, top to
 * bottom: name strip (avatar + name), life, status row (timer, floating mana, non-zero counters), command zone,
 * exile, library, graveyard. The column width is clamp(18% of the width, 90, 150) px; seats narrower than 400 px
 * use at most 90 px and 30% of the width.
 * <p>
 * Portrait seats (height > width, e.g. the side seats of a 4-5 player table): the zones become a strip along the
 * bottom edge, left to right: player block (name, life and status stacked), command zone, exile, library,
 * graveyard. The strip height is clamp(14% of the height, 70, 110) px. The battlefield gets the rest.
 * <p>
 * All rectangles are relative to the seat, inside [0,width]x[0,height] and pairwise disjoint.
 * Pixel limits are multiplied by the GUI scale.
 */
public final class PlaymatLayout {

    /** Gap between the seat edge / battlefield / zone area. */
    public static final int PAD = 4;
    /** Gap between zone cells. */
    public static final int GAP = 3;
    /** Inner padding of a pile cell. */
    public static final int CELL_PAD = 2;
    /** Gap between pile content (icon + count) and the zone label. */
    public static final int LABEL_GAP = 6;

    private static final double COLUMN_SHARE = 0.18;
    private static final int COLUMN_MIN = 90;
    private static final int COLUMN_MAX = 150;
    private static final int NARROW_SEAT = 400;
    private static final double NARROW_COLUMN_SHARE = 0.30;

    private static final double STRIP_SHARE = 0.14;
    private static final int STRIP_MIN = 70;
    private static final int STRIP_MAX = 110;
    private static final double STRIP_MAX_SHARE = 0.40;
    private static final double PLAYER_BLOCK_SHARE = 0.34;
    private static final int PLAYER_BLOCK_MIN = 70;
    private static final int PLAYER_BLOCK_MAX = 170;

    private static final double NAME_SHARE = 0.14;
    private static final int NAME_MIN = 20;
    private static final int NAME_MAX = 40;
    private static final double LIFE_SHARE = 0.18;
    private static final int LIFE_MIN = 24;
    private static final int LIFE_MAX = 56;
    private static final double STATUS_SHARE = 0.11;
    private static final int STATUS_MIN = 16;
    private static final int STATUS_MAX = 44;
    private static final int PILE_MIN = 20;

    private PlaymatLayout() {
    }

    public static final class Result {
        public final boolean portrait;
        public final Rectangle battlefield;
        /** Bounding box of the zone column (landscape) or zone strip (portrait). */
        public final Rectangle zones;
        public final Rectangle nameStrip;
        public final Rectangle life;
        /** Timer, floating mana and non-zero counters. */
        public final Rectangle status;
        public final Rectangle commandZone;
        public final Rectangle exile;
        public final Rectangle library;
        public final Rectangle graveyard;

        Result(boolean portrait, Rectangle battlefield, Rectangle zones, Rectangle nameStrip, Rectangle life, Rectangle status,
               Rectangle commandZone, Rectangle exile, Rectangle library, Rectangle graveyard) {
            this.portrait = portrait;
            this.battlefield = battlefield;
            this.zones = zones;
            this.nameStrip = nameStrip;
            this.life = life;
            this.status = status;
            this.commandZone = commandZone;
            this.exile = exile;
            this.library = library;
            this.graveyard = graveyard;
        }

        /** Battlefield and all zone cells (pairwise disjoint). */
        public List<Rectangle> all() {
            return Collections.unmodifiableList(Arrays.asList(battlefield, nameStrip, life, status, commandZone, exile, library, graveyard));
        }

        /** Zone cells: name strip, life, status and the four piles. */
        public List<Rectangle> zoneCells() {
            return Collections.unmodifiableList(Arrays.asList(nameStrip, life, status, commandZone, exile, library, graveyard));
        }

        /** Piles in display order: command zone, exile, library, graveyard. */
        public Rectangle[] piles() {
            return new Rectangle[]{commandZone, exile, library, graveyard};
        }

        /** Same layout moved by (dx, dy). */
        public Result translated(int dx, int dy) {
            return new Result(portrait, move(battlefield, dx, dy), move(zones, dx, dy), move(nameStrip, dx, dy), move(life, dx, dy),
                    move(status, dx, dy), move(commandZone, dx, dy), move(exile, dx, dy), move(library, dx, dy), move(graveyard, dx, dy));
        }

        private static Rectangle move(Rectangle r, int dx, int dy) {
            return new Rectangle(r.x + dx, r.y + dy, r.width, r.height);
        }
    }

    /**
     * Where the content (pile icon + count label) and the zone label go inside a pile cell.
     */
    public static final class PileSlots {
        /** Bounding box of icon + count. */
        public final Rectangle content;
        public final Rectangle icon;
        public final Rectangle count;
        /** Zone label, or null when the cell is too small for it. */
        public final Rectangle label;
        /** Count under the icon (narrow cell) instead of beside it. */
        public final boolean stacked;

        PileSlots(Rectangle content, Rectangle icon, Rectangle count, Rectangle label, boolean stacked) {
            this.content = content;
            this.icon = icon;
            this.count = count;
            this.label = label;
            this.stacked = stacked;
        }

        /** Same slots moved by (dx, dy). */
        public PileSlots translated(int dx, int dy) {
            return new PileSlots(Result.move(content, dx, dy), Result.move(icon, dx, dy), Result.move(count, dx, dy),
                    label == null ? null : Result.move(label, dx, dy), stacked);
        }
    }

    public static Result compute(int width, int height) {
        return compute(width, height, 1.0f);
    }

    public static Result compute(int width, int height, float scale) {
        int w = Math.max(0, width);
        int h = Math.max(0, height);
        float s = scale > 0 ? scale : 1.0f;
        if (h > w) {
            return computePortrait(w, h, s);
        }
        return computeLandscape(w, h, s);
    }

    /** Zone column width of a landscape seat. */
    public static int columnWidth(int width, float scale) {
        int w = Math.max(0, width);
        int min = px(COLUMN_MIN, scale);
        if (w < px(NARROW_SEAT, scale)) {
            return Math.min(min, (int) Math.round(w * NARROW_COLUMN_SHARE));
        }
        return clamp((int) Math.round(w * COLUMN_SHARE), min, px(COLUMN_MAX, scale));
    }

    private static Result computeLandscape(int w, int h, float s) {
        int colW = Math.min(columnWidth(w, s), Math.max(0, w - 3 * PAD));
        int innerH = Math.max(0, h - 2 * PAD);
        Rectangle zones = new Rectangle(Math.max(0, w - PAD - colW), Math.min(PAD, h), colW, innerH);
        Rectangle battlefield = new Rectangle(Math.min(PAD, w), Math.min(PAD, h), Math.max(0, zones.x - 2 * PAD), innerH);

        // heights: name, life, status, then 4 piles sharing the rest
        int gaps = 6 * GAP;
        int name = clamp((int) Math.round(innerH * NAME_SHARE), px(NAME_MIN, s), px(NAME_MAX, s));
        int life = clamp((int) Math.round(innerH * LIFE_SHARE), px(LIFE_MIN, s), px(LIFE_MAX, s));
        int status = clamp((int) Math.round(innerH * STATUS_SHARE), px(STATUS_MIN, s), px(STATUS_MAX, s));
        int top = name + life + status;
        int pilesH = innerH - gaps - top;
        int minPiles = 4 * px(PILE_MIN, s);
        if (pilesH < minPiles && top > 0) {
            // short seat: shrink the top cells first, keep the piles usable
            int available = Math.max(0, innerH - gaps - Math.min(minPiles, Math.max(0, innerH - gaps) / 2));
            double k = Math.min(1.0, available / (double) top);
            name = (int) Math.floor(name * k);
            life = (int) Math.floor(life * k);
            status = (int) Math.floor(status * k);
            pilesH = innerH - gaps - name - life - status;
        }
        if (pilesH < 0) {
            // degenerate: no room for gaps
            name = life = status = 0;
            pilesH = innerH;
            gaps = 0;
        }
        int gap = gaps == 0 ? 0 : GAP;
        int y = zones.y;
        Rectangle nameStrip = new Rectangle(zones.x, y, colW, name);
        y += name + gap;
        Rectangle lifeCell = new Rectangle(zones.x, y, colW, life);
        y += life + gap;
        Rectangle statusCell = new Rectangle(zones.x, y, colW, status);
        y += status + gap;
        Rectangle[] piles = new Rectangle[4];
        int pileH = pilesH / 4;
        int extra = pilesH - 4 * pileH;
        for (int i = 0; i < 4; i++) {
            int ph = pileH + (i < extra ? 1 : 0);
            piles[i] = new Rectangle(zones.x, y, colW, ph);
            y += ph + (i < 3 ? gap : 0);
        }
        return new Result(false, battlefield, zones, nameStrip, lifeCell, statusCell, piles[0], piles[1], piles[2], piles[3]);
    }

    private static Result computePortrait(int w, int h, float s) {
        int stripH = clamp((int) Math.round(h * STRIP_SHARE), px(STRIP_MIN, s), px(STRIP_MAX, s));
        stripH = Math.min(stripH, (int) Math.floor(h * STRIP_MAX_SHARE));
        int innerW = Math.max(0, w - 2 * PAD);
        Rectangle zones = new Rectangle(Math.min(PAD, w), Math.max(0, h - PAD - stripH), innerW, stripH);
        Rectangle battlefield = new Rectangle(Math.min(PAD, w), Math.min(PAD, h), innerW, Math.max(0, zones.y - 2 * PAD));

        // widths: player block, then 4 piles sharing the rest
        int gaps = 4 * GAP;
        int playerW = clamp((int) Math.round(innerW * PLAYER_BLOCK_SHARE), px(PLAYER_BLOCK_MIN, s), px(PLAYER_BLOCK_MAX, s));
        playerW = Math.min(playerW, Math.max(0, (innerW - gaps) / 2));
        int pilesW = innerW - gaps - playerW;
        if (pilesW < 0) {
            playerW = 0;
            pilesW = innerW;
            gaps = 0;
        }
        int gap = gaps == 0 ? 0 : GAP;

        // player block: name, life, status stacked
        int blockGaps = stripH >= 3 * GAP + 3 ? 2 * GAP : 0;
        int blockH = stripH - blockGaps;
        int name = (int) Math.round(blockH * 0.32);
        int life = (int) Math.round(blockH * 0.38);
        int status = blockH - name - life;
        int bGap = blockGaps == 0 ? 0 : GAP;
        int x = zones.x;
        int y = zones.y;
        Rectangle nameStrip = new Rectangle(x, y, playerW, name);
        Rectangle lifeCell = new Rectangle(x, y + name + bGap, playerW, life);
        Rectangle statusCell = new Rectangle(x, y + name + life + 2 * bGap, playerW, status);
        x += playerW + gap;

        Rectangle[] piles = new Rectangle[4];
        int pileW = pilesW / 4;
        int extra = pilesW - 4 * pileW;
        for (int i = 0; i < 4; i++) {
            int pw = pileW + (i < extra ? 1 : 0);
            piles[i] = new Rectangle(x, y, pw, stripH);
            x += pw + (i < 3 ? gap : 0);
        }
        return new Result(true, battlefield, zones, nameStrip, lifeCell, statusCell, piles[0], piles[1], piles[2], piles[3]);
    }

    /**
     * Places the pile content (icon + count) and the zone label inside a pile cell.
     * The content is left-aligned and vertically centered (the count beside the icon), or centered with the count
     * under the icon when the cell is too narrow. The label goes right of the content, or above it in a tall
     * cell, and is null when neither fits. All rectangles are inside the cell; the label never overlaps the content.
     */
    public static PileSlots pileSlots(Rectangle cell, Dimension icon, Dimension count, Dimension label) {
        Rectangle inner = new Rectangle(cell.x + CELL_PAD, cell.y + CELL_PAD,
                Math.max(0, cell.width - 2 * CELL_PAD), Math.max(0, cell.height - 2 * CELL_PAD));
        int sideW = icon.width + CELL_PAD + count.width;
        int sideH = Math.max(icon.height, count.height);
        int stackW = Math.max(icon.width, count.width);
        int stackH = icon.height + count.height;

        boolean stacked = inner.width < sideW && inner.height >= stackH;
        int contentW = stacked ? stackW : sideW;
        int contentH = stacked ? stackH : sideH;

        Rectangle labelRect = null;
        Rectangle area = inner; // where the content goes
        if (label != null && label.width > 0 && label.height > 0) {
            if (!stacked && inner.width >= sideW + LABEL_GAP + label.width && inner.height >= label.height) {
                labelRect = new Rectangle(inner.x + inner.width - label.width,
                        inner.y + (inner.height - label.height) / 2, label.width, label.height);
            } else if (inner.width >= Math.max(label.width, contentW) && inner.height >= label.height + CELL_PAD + contentH) {
                int lx = stacked ? inner.x + (inner.width - label.width) / 2 : inner.x;
                labelRect = new Rectangle(lx, inner.y, label.width, label.height);
                int top = label.height + CELL_PAD;
                area = new Rectangle(inner.x, inner.y + top, inner.width, inner.height - top);
            }
        }

        Rectangle iconRect;
        Rectangle countRect;
        if (stacked) {
            int cx = area.x + (area.width - contentW) / 2;
            int cy = area.y + (area.height - contentH) / 2;
            iconRect = new Rectangle(cx + (contentW - icon.width) / 2, cy, icon.width, icon.height);
            countRect = new Rectangle(cx + (contentW - count.width) / 2, cy + icon.height, count.width, count.height);
        } else {
            int cy = area.y + (area.height - contentH) / 2;
            iconRect = new Rectangle(area.x, cy + (contentH - icon.height) / 2, icon.width, icon.height);
            countRect = new Rectangle(area.x + icon.width + CELL_PAD, cy + (contentH - count.height) / 2, count.width, count.height);
        }
        // too small cells: clip to the cell (the button paints its icon clipped)
        iconRect = clip(iconRect, cell);
        countRect = clip(countRect, cell);
        if (countRect.intersects(iconRect)) {
            countRect = new Rectangle(countRect.x, countRect.y, 0, 0);
        }
        Rectangle content = iconRect.union(countRect);
        if (countRect.isEmpty()) {
            content = new Rectangle(iconRect);
        }
        if (labelRect != null && labelRect.intersects(content)) {
            labelRect = null;
        }
        return new PileSlots(content, iconRect, countRect, labelRect, stacked);
    }

    private static Rectangle clip(Rectangle r, Rectangle bounds) {
        int x1 = Math.max(r.x, bounds.x);
        int y1 = Math.max(r.y, bounds.y);
        int x2 = Math.min(r.x + r.width, bounds.x + bounds.width);
        int y2 = Math.min(r.y + r.height, bounds.y + bounds.height);
        return new Rectangle(Math.min(x1, bounds.x + bounds.width), Math.min(y1, bounds.y + bounds.height),
                Math.max(0, x2 - x1), Math.max(0, y2 - y1));
    }

    private static int px(int value, float scale) {
        return Math.round(value * scale);
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }
}
