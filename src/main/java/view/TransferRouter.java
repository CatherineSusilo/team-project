package view;

import adapter.viewmodel.ItemState;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Decides what dropping one bench item onto another means, from the two item types alone. No
 * Swing in here, so it can be tested without a window. Anything that is not a pouring gesture
 * is {@link Kind#NONE}, and the drop is just a move.
 */
final class TransferRouter {

  /** What a drop means. */
  enum Kind {
    /** Not a pouring gesture: an ordinary move. */
    NONE,
    /** A water or ether stock bottle onto a container: ask how many mL. */
    SOLVENT,
    /** A dropper bottle onto a container: one drop per click. */
    DROPS,
    /** The unknown sample's vial onto a container: ask how many grams. */
    GRAMS,
    /** A pipette onto a container: dispense, draw up or pump. */
    PIPETTE,
    /** A tube tipped onto the Büchner funnel: ask how many mL. */
    POUR,
    /** A vessel onto a pipette: the pipette draws from it. */
    DRAW
  }

  /** What a Pasteur pipette holds, in mL. */
  static final double PIPETTE_ML = 2.0;
  /** Where a draw starts when the step adds drops: enough for a few, as B4's hint says. */
  static final double DROPS_DRAW_ML = 0.5;
  static final double DEFAULT_GRAMS = 0.2;
  static final double MAX_GRAMS = 5.0;

  private static final Set<String> CONTAINERS = Set.of("CONICAL_TUBE", "TEST_TUBE",
      "GRADUATED_CYLINDER", "PIPETTE", "BEAKER", "WATCH_GLASS", "FILTRATION_FLASK",
      "BUCHNER_FUNNEL");
  private static final Set<String> DRAWABLE = Set.of("GRADUATED_CYLINDER", "CONICAL_TUBE",
      "TEST_TUBE");
  private static final Pattern DROPS = Pattern.compile("(\\d+)(?:\\s*-\\s*(\\d+))?\\s+drops");
  private static final Pattern TIMES = Pattern.compile("(\\d+)\\s+times");
  // "stir 5 times", "Stir it 5 times": the stir count B1 asks for. The number has to follow
  // "stir" straight away, so "use the stir rod, then mix 30 times" isn't 30 stirs.
  private static final Pattern STIRS = Pattern.compile("\\bstir(?:\\s+it)?\\s+(\\d+)\\s+times",
      Pattern.CASE_INSENSITIVE);
  private static final double CYLINDER_DEFAULT_ML = 6.0;
  private static final double TUBE_DEFAULT_ML = 2.0;
  private static final double OTHER_DEFAULT_ML = 1.0;
  private static final int A5_PUMPS = 15;
  private static final int FULL_MIX_PUMPS = 30;

  private TransferRouter() {
  }

  /**
   * What dropping {@code source} onto {@code target} means.
   *
   * @param source the item that was dragged
   * @param target the item it was dropped on
   * @return the kind of gesture, or NONE for a plain move
   */
  static Kind kindFor(ItemState source, ItemState target) {
    String from = source.getType();
    String onto = target.getType();
    if (!CONTAINERS.contains(onto)) {
      return Kind.NONE;
    }
    switch (from) {
      case "SOLVENT_BOTTLE":
        return Kind.SOLVENT;
      case "DROPPER":
        return Kind.DROPS;
      case "VIAL":
        return Kind.GRAMS;
      case "PIPETTE":
        return "PIPETTE".equals(onto) ? Kind.NONE : Kind.PIPETTE;
      case "CONICAL_TUBE":
      case "TEST_TUBE":
        if ("BUCHNER_FUNNEL".equals(onto)) {
          return Kind.POUR;
        }
        return "PIPETTE".equals(onto) ? Kind.DRAW : Kind.NONE;
      case "GRADUATED_CYLINDER":
        return "PIPETTE".equals(onto) ? Kind.DRAW : Kind.NONE;
      default:
        return Kind.NONE;
    }
  }

  /**
   * Whether a vessel can be drawn from with a pipette.
   *
   * @param type an item type name
   * @return true for the cylinders and tubes
   */
  static boolean isDrawable(String type) {
    return DRAWABLE.contains(type);
  }

  /**
   * How much liquid an item holds.
   *
   * @param item the item
   * @return the total of its layers, in mL
   */
  static double volumeOf(ItemState item) {
    double total = 0;
    for (double volume : item.getLayerVolumes()) {
      total += volume;
    }
    return total;
  }

  /**
   * The amount to pre-fill when a solvent bottle is dropped on a container: 6 mL for a cylinder
   * (the lab manual's amount), 2 mL for a tube or pipette, 1 mL otherwise.
   *
   * @param target the container
   * @return the pre-filled mL
   */
  static double defaultSolventMl(ItemState target) {
    switch (target.getType()) {
      case "GRADUATED_CYLINDER":
        return CYLINDER_DEFAULT_ML;
      case "CONICAL_TUBE":
      case "TEST_TUBE":
      case "PIPETTE":
        return TUBE_DEFAULT_ML;
      default:
        return OTHER_DEFAULT_ML;
    }
  }

  /**
   * Where a pipette draw starts. In a step that adds drops (B4 rinses with 2-3), starting at a
   * full pipette would draw far too much, so it starts at 0.5 mL, as B4's hint says.
   *
   * @param instruction the step's instruction
   * @param most the most the pipette can draw here, in mL
   * @return the amount to pre-fill, in mL
   */
  static double drawStart(String instruction, double most) {
    return dropGoal(instruction) > 0 ? Math.min(most, DROPS_DRAW_ML) : most;
  }

  /**
   * How many drops the current step asks for, read from its text ("10 drops", "2-3 drops").
   *
   * @param instruction the step's instruction
   * @return the most drops the step allows, or 0 if the text names none
   */
  static int dropGoal(String instruction) {
    Matcher matcher = DROPS.matcher(instruction);
    if (!matcher.find()) {
      return 0;
    }
    return Integer.parseInt(matcher.group(2) != null ? matcher.group(2) : matcher.group(1));
  }

  /**
   * How many stirs the step's text asks for, e.g. 5 for B1's "stir 5 times", or 0 if it asks
   * for none ("Mix about 30 times" is pumping, not stirring).
   *
   * @param instruction the current step's instruction
   * @return the stirs to count to
   */
  static int stirGoal(String instruction) {
    Matcher matcher = STIRS.matcher(instruction);
    return matcher.find() ? Integer.parseInt(matcher.group(1)) : 0;
  }

  /**
   * How many pipette pumps to pre-fill: the number in the step's text ("30 times"), otherwise 15
   * for A5 (half a mix, the lab manual's "about 1 minute") and 30 (a full mix) for anything
   * else, such as A9.
   *
   * @param title the step's title, e.g. "A5 Dissolve in the solvents"
   * @param instruction the step's instruction
   * @return the pre-filled number of pumps
   */
  static int pumpGoal(String title, String instruction) {
    Matcher matcher = TIMES.matcher(instruction);
    if (matcher.find()) {
      return Integer.parseInt(matcher.group(1));
    }
    return title.startsWith("A5") ? A5_PUMPS : FULL_MIX_PUMPS;
  }

  /**
   * Describes what is inside an item for the caption under it, e.g. "ether 4.0 mL, water 2.0 mL".
   *
   * @param item the item
   * @return the contents, or "" for an empty item
   */
  static String contentsOf(ItemState item) {
    StringBuilder text = new StringBuilder();
    for (int i = 0; i < item.getLayerPhases().size(); i++) {
      double volume = item.getLayerVolumes().get(i);
      if (volume <= 0) {
        continue;
      }
      if (text.length() > 0) {
        text.append(", ");
      }
      text.append(nameOf(item.getLayerPhases().get(i))).append(' ')
          .append(String.format(java.util.Locale.ROOT, "%.1f mL", volume));
    }
    if (item.hasSolid()) {
      text.append(text.length() > 0 ? ", solid" : "solid");
    }
    if (item.isCold()) {
      text.append(text.length() > 0 ? ", cold" : "cold");
    }
    if (item.isCovered()) {
      text.append(text.length() > 0 ? ", covered" : "covered");
    }
    return text.toString();
  }

  private static String nameOf(String phase) {
    switch (phase) {
      case "ORGANIC":
        return "ether";
      case "AQUEOUS":
        return "water";
      default:
        return phase.toLowerCase(java.util.Locale.ROOT);
    }
  }
}
