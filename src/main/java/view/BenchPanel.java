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
  private static final int HEADER_HEIGHT = 34;
  private static final int MAX_SIZE = 110;
  // B2's equipment is drawn bigger or smaller than the rest, to look right next to each other:
  // the tall clamp stand beside the flask it holds, the wide ice bath that three tubes and
  // cylinders fit in, and the funnel that sits on the flask. MoveItemInteractor lines things up
  // to match these sizes.
  private static final int STAND_SIZE = 170;
  private static final int ICE_BATH_SIZE = 190;
  private static final int FUNNEL_SIZE = 75;
  private static final int BOX_SIZE = 70;
  private static final int MIN_HIT_HEIGHT = 40;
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
    // front first, in the order they're drawn (see drawOrder)
    List<ItemState> order = drawOrder();
    for (int i = order.size() - 1; i >= 0; i--) {
      ItemState item = order.get(i);
      if (item.getId().equals(excludeId)) {
        continue;
      }
      Dimension size = sizeOf(templateOf(item));
      // a flat thing like the watch glass is easier to hit than it looks
      double halfHeight = Math.max(size.height / 2.0, MIN_HIT_HEIGHT / 2.0);
      if (Math.abs(point.x - item.getX()) <= size.width / 2.0
          && Math.abs(point.y - item.getY()) <= halfHeight) {
        return item.getId();
      }
    }
    return null;
  }

  // What things sit on or in is drawn first, so what's on it shows in front (and is the one a
  // drop lands on): the scale, then the ice bath, the clamp stand, beakers and the flask, then
  // everything else (the tube in the beaker, the funnel on the flask, ...).
  private List<ItemState> drawOrder() {
    List<ItemState> order = new java.util.ArrayList<>();
    for (String back : List.of("scale", "ice_bath", "clamp_stand", "beaker", "flask")) {
      for (ItemState item : items) {
        if (back.equals(templateOf(item))) {
          order.add(item);
        }
      }
    }
    for (ItemState item : items) {
      if (!order.contains(item)) {
        order.add(item);
      }
    }
    return order;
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
    int largest = MAX_SIZE;
    if ("clamp_stand".equals(templateId)) {
      largest = STAND_SIZE;
    }
    if ("ice_bath".equals(templateId)) {
      largest = ICE_BATH_SIZE;
    }
    if ("funnel".equals(templateId)) {
      largest = FUNNEL_SIZE;
    }
    double scale = Math.min(maxScale(templateId), (double) largest
        / Math.max(sprite.getWidth(null), sprite.getHeight(null)));
    return new Dimension((int) Math.round(sprite.getWidth(null) * scale),
        (int) Math.round(sprite.getHeight(null) * scale));
  }

  // Only the ice bath is drawn bigger than its picture; everything else is only ever shrunk.
  private static double maxScale(String templateId) {
    if ("ice_bath".equals(templateId)) {
      return 2.0;
    }
    return 1.0;
  }

  @Override
  protected void paintComponent(Graphics graphics) {
    super.paintComponent(graphics);
    Graphics2D g = (Graphics2D) graphics.create();
    g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
    g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
        RenderingHints.VALUE_INTERPOLATION_BILINEAR);
    drawHood(g);
    List<ItemState> order = drawOrder();
    for (ItemState item : order) {
      boolean moving = item.getId().equals(draggedId) && dragCentre != null;
      int x = moving ? dragCentre.x : (int) item.getX();
      int y = moving ? dragCentre.y : (int) item.getY();
      // only the tube itself shakes a few px side to side; its text stays put, and
      // a tube that's being dragged follows the cursor without shaking
      int shake = isWobbling(item.getId()) && !moving
          ? (int) Math.round(3 * Math.sin(wobbleFramesLeft * 1.6)) : 0;
      drawThing(g, templateOf(item), item.getLabel(), x, y, 1f,
          SpriteCatalog.spriteFor(item), shake, false);
    }
    // the words go on after every picture, so no picture covers them
    for (ItemState item : order) {
      boolean moving = item.getId().equals(draggedId) && dragCentre != null;
      final int x = moving ? dragCentre.x : (int) item.getX();
      final int y = moving ? dragCentre.y : (int) item.getY();
      ItemState support = null;
      if (!moving) {
        support = supportOf(item, order);
      }
      if (support != null && "beaker".equals(templateOf(item))) {
        continue;   // a beaker on the scale: the scale and the tube in it say what's there
      }
      if ("clamp_stand".equals(templateOf(item)) && holdsSomething(item, order)) {
        continue;   // the flask in its clamp says what's there
      }
      // the flask in the clamp keeps its words under it; anything else sitting in or on
      // something has them above it, clear of the other one's
      boolean above = support != null && !"clamp_stand".equals(templateOf(support));
      boolean inBath = support != null && "ice_bath".equals(templateOf(support));
      boolean showContents = !contentsText(item).isEmpty() && !inBath;
      drawCaption(g, templateOf(item), item.getLabel(), x, y, above, showContents);
      if (showContents) {
        drawContents(g, item, x, y, above);
      }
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

  // What the item says it holds, e.g. "ether 4.0 mL", or what a scale reads, or "" for nothing.
  private String contentsText(ItemState item) {
    if ("VACUUM_TAP".equals(item.getType())) {
      return "";                                      // the picture says Vac On or Vac Off
    }
    String text = TransferRouter.contentsOf(item);
    if (!item.getDisplay().isEmpty()) {
      text = item.getDisplay();
    }
    if ("MELTING_POINT_APP".equals(item.getType()) && !meltingRange.isEmpty()) {
      text = "melts " + meltingRange;
    }
    return text;
  }

  /**
   * A small line of text under the label saying what is in the item, e.g. "ether 4.0 mL". For
   * an item sitting in or on another (A4), it goes just above the item instead.
   */
  private void drawContents(Graphics2D g, ItemState item, int cx, int cy, boolean above) {
    String text = contentsText(item);
    if (text.isEmpty()) {
      return;
    }
    Dimension size = sizeOf(templateOf(item));
    g.setColor(new Color(0x555555));
    g.setFont(Theme.SANS_REGULAR.deriveFont(Theme.BODY_SIZE_SMALL - 1f));
    FontMetrics metrics = g.getFontMetrics();
    int baseline = cy + size.height / 2 + metrics.getAscent() * 2 + 4;
    if (above) {
      baseline = cy - size.height / 2 - metrics.getDescent() - 4;
    }
    g.drawString(text, cx - metrics.stringWidth(text) / 2, baseline);
    // one more line for the stirs, green once the step's count is reached. A full line height
    // below, so letters that hang down (the "p" in "pH") don't touch it.
    String stirred = stirText(item.getStirs(), stirGoal);
    if (!stirred.isEmpty()) {
      g.setColor(stirGoal > 0 && item.getStirs() >= stirGoal ? Theme.GREEN : new Color(0x555555));
      int stirLine = baseline + metrics.getHeight();
      if (above) {
        stirLine = baseline - 2 * metrics.getHeight();
      }
      g.drawString(stirred, cx - metrics.stringWidth(stirred) / 2, stirLine);
    }
  }

  // What the item sits in or on, drawn before it (the scale under the beaker, the beaker under
  // the tube, the clamp stand holding the flask, the ice bath), or null if it stands on its own.
  private static ItemState supportOf(ItemState item, List<ItemState> order) {
    double bottom = item.getY() + sizeOf(templateOf(item)).height / 2.0;
    ItemState support = null;
    for (ItemState other : order) {
      if (other == item) {
        return support;                               // only the ones drawn before it
      }
      Dimension size = sizeOf(templateOf(other));
      if (Math.abs(item.getX() - other.getX()) <= size.width / 2.0
          && bottom >= other.getY() - size.height / 2.0 - 2
          && bottom <= other.getY() + size.height / 2.0) {
        support = other;                              // the last one drawn is right under it
      }
    }
    return support;
  }

  // Whether something sits in or on this item.
  private static boolean holdsSomething(ItemState item, List<ItemState> order) {
    for (ItemState other : order) {
      if (other != item && supportOf(other, order) == item) {
        return true;
      }
    }
    return false;
  }

  private static void drawThing(Graphics2D g, String templateId, String label, int cx, int cy,
      float alpha, Image current) {
    drawThing(g, templateId, label, cx, cy, alpha, current, 0, true);
  }

  // shake moves only the sprite sideways (a stir's wobble); the caption stays where it is
  private static void drawThing(Graphics2D g, String templateId, String label, int cx, int cy,
      float alpha, Image current, int shake, boolean withCaption) {
    g.setComposite(java.awt.AlphaComposite.getInstance(java.awt.AlphaComposite.SRC_OVER,
        alpha));
    Dimension size = sizeOf(templateId);
    int left = cx - size.width / 2 + shake;
    int top = cy - size.height / 2;
    Image base = SpriteCatalog.spriteOf(templateId);
    Image sprite = current != null ? current : base;
    if (sprite != null && base != null && sameSize(sprite, base)) {
      g.drawImage(sprite, left, top, size.width, size.height, null);
    } else if (sprite != null && base != null) {
      // a picture of a different size (the cold cylinder with its snowflake, the covered one
      // with its cap) is drawn at the same scale, standing on the same spot, so it isn't squished
      double scale = (double) size.width / base.getWidth(null);
      int width = (int) Math.round(sprite.getWidth(null) * scale);
      int height = (int) Math.round(sprite.getHeight(null) * scale);
      int shift = (int) Math.round((SpriteCatalog.footCentre(base)
          - SpriteCatalog.footCentre(sprite)) * scale);
      g.drawImage(sprite, left + shift, top + size.height - height, width, height, null);
    } else if (sprite != null) {
      g.drawImage(sprite, left, top, size.width, size.height, null);
    } else {
      g.setColor(Color.WHITE);
      g.fillRoundRect(left, top, size.width, size.height, 12, 12);
      g.setColor(Color.GRAY);
      g.drawRoundRect(left, top, size.width, size.height, 12, 12);
    }
    if (withCaption) {
      drawCaption(g, templateId, label, cx, cy, false, false);
    }
    g.setComposite(java.awt.AlphaComposite.SrcOver);
  }

  private static boolean sameSize(Image one, Image other) {
    return one.getWidth(null) == other.getWidth(null)
        && one.getHeight(null) == other.getHeight(null);
  }

  // The item's name (or its label) under it, or above it, over its contents line, if it sits
  // in or on another item.
  private static void drawCaption(Graphics2D g, String templateId, String label, int cx, int cy,
      boolean above, boolean hasContents) {
    Dimension size = sizeOf(templateId);
    int top = cy - size.height / 2;
    g.setColor(Color.DARK_GRAY);
    Font font = Theme.SANS_REGULAR.deriveFont(Theme.BODY_SIZE_SMALL);
    g.setFont(font);
    FontMetrics metrics = g.getFontMetrics();
    String caption = label.isEmpty() ? SpriteCatalog.nameOf(templateId) : label;
    int baseline = top + size.height + metrics.getAscent() + 2;
    if (above) {
      baseline = top - metrics.getDescent() - 4;
      if (hasContents) {
        baseline -= metrics.getHeight();
      }
    }
    g.drawString(caption, cx - metrics.stringWidth(caption) / 2, baseline);
  }
}
