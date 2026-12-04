package view;

import adapter.viewmodel.ItemState;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.Point;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.List;
import javax.swing.JPanel;
import javax.swing.Timer;

/**
 * The fume-hood bench. Draws every item at its place and lets the student drag them around.
 */
class BenchPanel extends JPanel {

  private static final Color HOOD = new Color(0xE4E7EC);
  private static final Color DARK = new Color(0x3A3A3A);
  private static final Color EMULSION = new Color(0xE8E2C8);
  private static final int HEADER_HEIGHT = 34;
  private static final int MAX_SIZE = 110;
  private static final int BOX_SIZE = 70;
  /** A stir makes the tube wobble for this many frames of {@link #WOBBLE_MS} each. */
  private static final int WOBBLE_FRAMES = 10;
  private static final int WOBBLE_MS = 35;

  private final DragDropManager manager;
  private List<ItemState> items = List.of();
  private String meltingRange = "";
  private String draggedId;
  private Point dragCentre;
  private Point grabOffset = new Point();
  private String ghostTemplate;
  private Point ghostCentre;
  private int stirGoal;
  private String wobblingId;
  private int wobbleFramesLeft;
  private final Timer wobble = new Timer(WOBBLE_MS, event -> nextWobbleFrame());

  /**
   * Builds the bench.
   *
   * @param manager told when an item is let go
   */
  BenchPanel(DragDropManager manager) {
    this.manager = manager;
    setBackground(HOOD);
    setPreferredSize(new Dimension(560, 480));
    MouseAdapter mouse = new MouseAdapter() {
      @Override
      public void mousePressed(MouseEvent event) {
        if (event.isPopupTrigger() || event.isControlDown()) {
          showMenu(event);
          return;
        }
        grab(event.getPoint());
      }

      @Override
      public void mouseClicked(MouseEvent event) {
        if (event.getClickCount() == 2) {
          showMenu(event);
        }
      }

      @Override
      public void mouseDragged(MouseEvent event) {
        if (draggedId != null) {
          dragCentre = new Point(event.getX() + grabOffset.x, event.getY() + grabOffset.y);
          repaint();
        }
      }

      @Override
      public void mouseReleased(MouseEvent event) {
        if (event.isPopupTrigger()) {
          showMenu(event);
          return;
        }
        release();
      }
    };
    addMouseListener(mouse);
    addMouseMotionListener(mouse);
  }

  /**
   * Shows what is on the bench.
   *
   * @param newItems the items, back to front
   */
  void showItems(List<ItemState> newItems) {
    this.items = List.copyOf(newItems);
    repaint();
  }

  /**
   * Says how many stirs the current step asks for, shown as "stirred 3 / 5" under the tube.
   *
   * @param goal the stirs the step asks for, e.g. 5 in B1, or 0 if it doesn't say
   */
  void showStirGoal(int goal) {
    this.stirGoal = goal;
    repaint();
  }

  /**
   * What the bench says under a stirred tube.
   *
   * @param stirs how many times it has been stirred
   * @param goal how many the step asks for, or 0
   * @return e.g. "stirred 3 / 5", or "" if it hasn't been stirred
   */
  static String stirText(int stirs, int goal) {
    if (stirs <= 0) {
      return "";
    }
    return goal > 0 ? "stirred " + stirs + " / " + goal : "stirred " + stirs;
  }

  boolean isWobbling(String id) {
    return id.equals(wobblingId);
  }

  /**
   * Makes an item shake for a moment, so the student sees their stir go in. Called for the
   * student's own stir, not worked out from the state: a new lab or an Undo never shakes.
   *
   * @param id the item that was stirred
   */
  void wobble(String id) {
    wobblingId = id;
    wobbleFramesLeft = WOBBLE_FRAMES;
    wobble.start();
  }

  private void nextWobbleFrame() {
    wobbleFramesLeft--;
    if (wobbleFramesLeft <= 0) {
      wobble.stop();
      wobblingId = null;
    }
    repaint();
  }

  /**
   * Shows the melting range the app measured under the melting point app.
   *
   * @param range e.g. "135-136 °C", or "" before anything was measured
   */
  void showMeltingRange(String range) {
    this.meltingRange = range == null ? "" : range;
    repaint();
  }

  /**
   * Shows a faint copy of a tray item following the mouse, or hides it.
   *
   * @param templateId the tray item being dragged, or null for none
   * @param centre where it is, or null to hide it
   */
  void showGhost(String templateId, Point centre) {
    this.ghostTemplate = templateId;
    this.ghostCentre = centre;
    repaint();
  }

  /**
   * Finds which item sits at a point.
   *
   * @param point a point on the bench
   * @return the id of the topmost item there, or null if there is none
   */
  String itemAt(Point point) {
    return itemAt(point, null);
  }

  /**
   * Finds which item sits at a point, ignoring one (the item being dragged).
   *
   * @param point a point on the bench
   * @param excludeId the id to skip, or null
   * @return the id of the topmost other item there, or null if there is none
   */
  String itemAt(Point point, String excludeId) {
    for (int i = items.size() - 1; i >= 0; i--) {
      ItemState item = items.get(i);
      if (item.getId().equals(excludeId)) {
        continue;
      }
      Dimension size = sizeOf(templateOf(item));
      if (Math.abs(point.x - item.getX()) <= size.width / 2.0
          && Math.abs(point.y - item.getY()) <= size.height / 2.0) {
        return item.getId();
      }
    }
    return null;
  }

  /**
   * Looks an item up by id.
   *
   * @param id the item's id
   * @return its state, or null if it is not on the bench
   */
  ItemState stateOf(String id) {
    for (ItemState item : items) {
      if (item.getId().equals(id)) {
        return item;
      }
    }
    return null;
  }

  // Right-click (or double-click) an item to see what can be done to it.
  private void showMenu(MouseEvent event) {
    String id = itemAt(event.getPoint());
    if (id == null) {
      return;
    }
    draggedId = null;
    dragCentre = null;
    javax.swing.JPopupMenu menu = new javax.swing.JPopupMenu();
    for (ItemActions.Action action : ItemActions.forItem(stateOf(id))) {
      javax.swing.JMenuItem entry = new javax.swing.JMenuItem(action.getText());
      entry.addActionListener(click -> manager.useItem(id, action));
      menu.add(entry);
    }
    if (menu.getComponentCount() > 0) {
      menu.show(this, event.getX(), event.getY());
    }
  }

  private void grab(Point point) {
    draggedId = itemAt(point);
    if (draggedId == null) {
      return;
    }
    for (ItemState item : items) {
      if (item.getId().equals(draggedId)) {
        grabOffset = new Point((int) item.getX() - point.x, (int) item.getY() - point.y);
        dragCentre = new Point((int) item.getX(), (int) item.getY());
      }
    }
  }

  private void release() {
    if (draggedId == null) {
      return;
    }
    String id = draggedId;
    int x = Math.max(0, Math.min(getWidth(), dragCentre.x));
    int y = Math.max(0, Math.min(getHeight(), dragCentre.y));
    draggedId = null;
    dragCentre = null;
    manager.itemMoved(id, x, y);
    repaint();
  }

  private static String templateOf(ItemState item) {
    String id = item.getId();
    int dash = id.lastIndexOf('-');
    return dash < 0 ? id : id.substring(0, dash);
  }

  private static Dimension sizeOf(String templateId) {
    Image sprite = SpriteCatalog.spriteOf(templateId);
    if (sprite == null) {
      return new Dimension(BOX_SIZE, BOX_SIZE);
    }
    double scale = Math.min(1.0, (double) MAX_SIZE
        / Math.max(sprite.getWidth(null), sprite.getHeight(null)));
    return new Dimension((int) Math.round(sprite.getWidth(null) * scale),
        (int) Math.round(sprite.getHeight(null) * scale));
  }

  @Override
  protected void paintComponent(Graphics graphics) {
    super.paintComponent(graphics);
    Graphics2D g = (Graphics2D) graphics.create();
    g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
    g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
        RenderingHints.VALUE_INTERPOLATION_BILINEAR);
    drawHood(g);
    for (ItemState item : items) {
      boolean moving = item.getId().equals(draggedId) && dragCentre != null;
      int x = moving ? dragCentre.x : (int) item.getX();
      int y = moving ? dragCentre.y : (int) item.getY();
      // only the tube itself shakes a few px side to side; its layer bar and text stay put, and
      // a tube that's being dragged follows the cursor without shaking
      int shake = isWobbling(item.getId()) && !moving
          ? (int) Math.round(3 * Math.sin(wobbleFramesLeft * 1.6)) : 0;
      drawThing(g, templateOf(item), item.getLabel(), x, y, 1f,
          SpriteCatalog.spriteFor(item), shake);
      drawLayers(g, item, x, y);
      drawContents(g, item, x, y);
    }
    if (ghostTemplate != null && ghostCentre != null) {
      drawThing(g, ghostTemplate, "", ghostCentre.x, ghostCentre.y, 0.5f, null);
    }
    g.dispose();
  }

  /** The fume hood itself: the dark title bar, the Vac box and the edge of the counter. */
  private void drawHood(Graphics2D g) {
    g.setColor(DARK);
    g.fillRect(0, 0, getWidth(), HEADER_HEIGHT);
    g.setFont(new Font(Font.MONOSPACED, Font.BOLD, 11));
    g.setColor(Color.WHITE);
    String title = "Fume Hood";
    g.drawString(title, (getWidth() - g.getFontMetrics().stringWidth(title)) / 2,
        HEADER_HEIGHT / 2 + 4);
    int boxLeft = getWidth() - 74;
    int boxTop = HEADER_HEIGHT + 58;
    g.setColor(new Color(0xD5D9DF));
    g.fillRect(boxLeft, boxTop, 62, 28);
    g.setColor(new Color(0x222222));
    g.setStroke(new java.awt.BasicStroke(2f));
    g.drawRect(boxLeft, boxTop, 62, 28);
    g.setFont(new Font(Font.MONOSPACED, Font.BOLD, 10));
    g.drawString("Vac", boxLeft + 1, boxTop + 42);
    g.setStroke(new java.awt.BasicStroke(1f));
    g.setColor(DARK);
    g.fillRect(0, getHeight() - 6, getWidth(), 6);
  }

  /** A thin stacked bar beside the item: ether on top, water below, solid at the bottom. */
  private static void drawLayers(Graphics2D g, ItemState item, int cx, int cy) {
    double total = TransferRouter.volumeOf(item);
    if (total <= 0) {
      return;
    }
    Dimension size = sizeOf(templateOf(item));
    int barHeight = Math.max(20, size.height / 2);
    int left = cx + size.width / 2 + 4;
    int bottom = cy + barHeight / 2;
    int used = 0;
    if (!item.isSettled()) {
      // One cloudy colour until the layers have separated.
      g.setColor(EMULSION);
      g.fillRect(left, bottom - barHeight, 8, barHeight);
      g.setColor(Color.DARK_GRAY);
      g.drawRect(left, bottom - barHeight, 8, barHeight);
      return;
    }
    for (int i = 0; i < item.getLayerPhases().size(); i++) {
      double volume = item.getLayerVolumes().get(i);
      int height = (int) Math.round(barHeight * volume / total);
      g.setColor(layerColour(item.getLayerPhases().get(i)));
      g.fillRect(left, bottom - used - height, 8, height);
      used += height;
    }
    g.setColor(Color.DARK_GRAY);
    g.drawRect(left, bottom - barHeight, 8, barHeight);
  }

  /** The colour a layer is drawn in; the bottom layer comes first in the item's lists. */
  static Color layerColour(String phase) {
    switch (phase) {
      case "ORGANIC":
        return new Color(0xF2C94C);
      case "AQUEOUS":
        return new Color(0x6FB7E9);
      default:
        return new Color(0xCFCFCF);
    }
  }

  /** A small line of text under the label saying what is in the item, e.g. "ether 4.0 mL". */
  private void drawContents(Graphics2D g, ItemState item, int cx, int cy) {
    String text = TransferRouter.contentsOf(item);
    if (!item.getDisplay().isEmpty()) {
      text = item.getDisplay();
    }
    if ("MELTING_POINT_APP".equals(item.getType()) && !meltingRange.isEmpty()) {
      text = "melts " + meltingRange;
    }
    if (text.isEmpty()) {
      return;
    }
    Dimension size = sizeOf(templateOf(item));
    g.setColor(new Color(0x555555));
    g.setFont(Theme.SANS_REGULAR.deriveFont(Theme.BODY_SIZE_SMALL - 1f));
    FontMetrics metrics = g.getFontMetrics();
    g.drawString(text, cx - metrics.stringWidth(text) / 2,
        cy + size.height / 2 + metrics.getAscent() * 2 + 4);
    // one more line for the stirs, green once the step's count is reached. A full line height
    // below, so letters that hang down (the "p" in "pH") don't touch it.
    String stirred = stirText(item.getStirs(), stirGoal);
    if (!stirred.isEmpty()) {
      g.setColor(stirGoal > 0 && item.getStirs() >= stirGoal ? Theme.GREEN : new Color(0x555555));
      g.drawString(stirred, cx - metrics.stringWidth(stirred) / 2,
          cy + size.height / 2 + metrics.getAscent() * 2 + 4 + metrics.getHeight());
    }
  }

  private static void drawThing(Graphics2D g, String templateId, String label, int cx, int cy,
      float alpha, Image current) {
    drawThing(g, templateId, label, cx, cy, alpha, current, 0);
  }

  // shake moves only the sprite sideways (a stir's wobble); the caption stays where it is
  private static void drawThing(Graphics2D g, String templateId, String label, int cx, int cy,
      float alpha, Image current, int shake) {
    g.setComposite(java.awt.AlphaComposite.getInstance(java.awt.AlphaComposite.SRC_OVER,
        alpha));
    Dimension size = sizeOf(templateId);
    int left = cx - size.width / 2 + shake;
    int top = cy - size.height / 2;
    Image sprite = current != null ? current : SpriteCatalog.spriteOf(templateId);
    if (sprite != null) {
      g.drawImage(sprite, left, top, size.width, size.height, null);
    } else {
      g.setColor(Color.WHITE);
      g.fillRoundRect(left, top, size.width, size.height, 12, 12);
      g.setColor(Color.GRAY);
      g.drawRoundRect(left, top, size.width, size.height, 12, 12);
    }
    g.setColor(Color.DARK_GRAY);
    Font font = Theme.SANS_REGULAR.deriveFont(Theme.BODY_SIZE_SMALL);
    g.setFont(font);
    FontMetrics metrics = g.getFontMetrics();
    String caption = label.isEmpty() ? SpriteCatalog.nameOf(templateId) : label;
    g.drawString(caption, cx - metrics.stringWidth(caption) / 2,
        top + size.height + metrics.getAscent() + 2);
    g.setComposite(java.awt.AlphaComposite.SrcOver);
  }
}
