package view;

import java.awt.Image;
import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;
import javax.imageio.ImageIO;

/**
 * What the tray and bench show for each template id: a name and a sprite picture. A template
 * without a sprite is drawn as a labelled box.
 */
final class SpriteCatalog {

  private static final Map<String, String[]> ENTRIES = new HashMap<>();
  private static final Map<String, Image> IMAGES = new HashMap<>();
  private static final Map<Image, Double> FEET = new HashMap<>();
  // A cylinder at or above this many mL is drawn full (A3 measures about 6 mL, 5 to 7 is fine)
  private static final double FULL_CYLINDER_ML = 5.0;
  // Less water than this under the ether means the water layer was taken out (A8, A9)
  private static final double WATER_LEFT_ML = 1.0;
  // A test tube with at least this many mL has both washes in it (A9), not just the first (A8)
  private static final double COMBINED_EXTRACTS_ML = 3.0;

  static {
    add("conical_tube", "Conical tube", "conical-tube--unlabeled");
    add("test_tube", "Test tube", "test-tube--emptied");
    add("cylinder", "Graduated cylinder", "graduated-cylinder--unlabeled");
    add("beaker", "Beaker", "beaker--empty");
    add("watch_glass", "Watch glass", "tools--watch-glass");
    add("pipette", "Pasteur pipette", "pasteur-pipette--empty");
    add("stir_rod", "Stir rod", "stir-rod--resting");
    add("spatula", "Spatula", "tools--spatula");
    add("naoh_bottle", "NaOH (3 M)", "dropper-bottle--naoh");
    add("hcl_bottle", "HCl (3 M)", "dropper-bottle--hcl");
    add("water_bottle", "Distilled water", "material--distilled-water");
    add("ether_bottle", "Diethyl ether", "material--diethyl-ether-stock");
    add("unknown_vial", "Unknown sample", "material--unknown-sample");
    add("scale", "Balance", "balance--tared");
    add("ice_bath", "Ice bath", "ice-bath--default");
    add("clamp_stand", "Clamp stand", "filtration--clamp-stand");
    add("flask", "Filtration flask", "filtration--flask-empty");
    add("funnel", "Büchner funnel", "buchner-funnel--empty");
    add("vacuum_tap", "Vacuum tap", "vacuum-tap--off");
    add("melting_point_app", "Melting point app", "melting-point--idle");
    add("ir_spectrometer", "IR spectrometer", "ir-spectrometer--idle");
  }

  private SpriteCatalog() {
  }

  private static void add(String templateId, String name, String sprite) {
    ENTRIES.put(templateId, new String[] {name, sprite});
  }

  /**
   * The name shown for a template.
   *
   * @param templateId the template's id
   * @return its display name, or the id itself if it is unknown
   */
  static String nameOf(String templateId) {
    String[] entry = ENTRIES.get(templateId);
    return entry == null ? templateId : entry[0];
  }

  /**
   * The sprite picture for a template.
   *
   * @param templateId the template's id
   * @return the picture, or null if it has none or it can't be read
   */
  static Image spriteOf(String templateId) {
    String[] entry = ENTRIES.get(templateId);
    if (entry == null || entry[1] == null) {
      return null;
    }
    return IMAGES.computeIfAbsent(entry[1], SpriteCatalog::load);
  }

  /**
   * The picture for an item as it is now: the tube with solid in it, with two layers, with a
   * label on it. Items with no special picture get their usual one.
   *
   * @param item the item as the screen has it
   * @return the picture, or null if the item has none
   */
  static Image spriteFor(adapter.viewmodel.ItemState item) {
    String id = item.getId();
    int dash = id.lastIndexOf('-');
    String template = dash < 0 ? id : id.substring(0, dash);
    String variant = null;
    if ("conical_tube".equals(template)) {
      variant = conicalVariant(item);
    }
    if ("cylinder".equals(template)) {
      variant = cylinderVariant(item);
    }
    if ("pipette".equals(template)) {
      variant = pipetteVariant(item);
    }
    if ("test_tube".equals(template)) {
      variant = testTubeVariant(item);
    }
    if ("flask".equals(template) && hasLiquid(item)) {
      variant = "filtration--flask-filtrate";        // B3: the filtrate ran through into it
    }
    if ("funnel".equals(template)) {
      variant = funnelVariant(item);
    }
    if ("vacuum_tap".equals(template) && "on".equals(item.getDisplay())) {
      variant = "vacuum-tap--on";                    // B3, B5: the vacuum is running
    }
    if ("spatula".equals(template) && item.hasSolid()) {
      variant = "tools--spatula-solid";              // B6: the solid scraped off the funnel
    }
    if ("watch_glass".equals(template) && item.hasSolid()) {
      variant = "tools--watch-glass-api";            // B6: the dried solid on the glass
    }
    if (variant != null) {
      Image image = IMAGES.computeIfAbsent(variant, SpriteCatalog::load);
      if (image != null) {
        return image;
      }
    }
    return spriteOf(template);
  }

  // The conical tube through Task A: the solid (A4), ether on it (A5), ether on water (A5),
  // being mixed (A5, A7, A9), with NaOH in the water (A6), and with the water taken out, so only
  // a little is left under the ether (A8, A9).
  private static String conicalVariant(adapter.viewmodel.ItemState item) {
    boolean ether = item.getLayerPhases().contains("ORGANIC");
    double waterMl = 0;
    for (int i = 0; i < item.getLayerPhases().size(); i++) {
      if ("AQUEOUS".equals(item.getLayerPhases().get(i))) {
        waterMl += item.getLayerVolumes().get(i);
      }
    }
    boolean water = waterMl > 0;
    if (!item.isSettled() && ether && water) {
      return "conical-tube--mixing";
    }
    if (ether && water && waterMl < WATER_LEFT_ML) {
      return "conical-tube--aqueous-removed";
    }
    if (ether && water && item.dropsOf("NaOH") > 0) {
      return "conical-tube--after-naoh";
    }
    if (ether && water) {
      return "conical-tube--ether-water";
    }
    // only ether: just added on the solid (A5), or left once all the water was taken out (A8, A9,
    // after the NaOH, or with no solid left)
    if (ether && (item.dropsOf("NaOH") > 0 || !item.hasSolid())) {
      return "conical-tube--aqueous-removed";
    }
    if (ether) {
      return "conical-tube--ether-dissolved";
    }
    if (item.hasSolid() && !water) {
      return "conical-tube--solid-sample";
    }
    if (!item.getLabel().isEmpty() && item.getLayerPhases().isEmpty()) {
      return "conical-tube--labeled";
    }
    return null;
  }

  // The test tube in Task B: the first water layer (A8), both washes together (A9), and the
  // solid HCl brings out (B1). Empty, it's the labelled tube.
  private static String testTubeVariant(adapter.viewmodel.ItemState item) {
    if (item.hasSolid()) {
      return "test-tube--precipitate-hcl";
    }
    double ml = volumeOf(item);
    if (ml >= COMBINED_EXTRACTS_ML) {
      return "test-tube--combined-extracts";
    }
    if (ml > 0) {
      return "test-tube--1st-extract";
    }
    if (!item.getLabel().isEmpty()) {
      return "test-tube--labeled";
    }
    return null;
  }

  // The funnel: filter paper in it (B2), the solid on the paper (B3), dried by the vacuum (B5).
  private static String funnelVariant(adapter.viewmodel.ItemState item) {
    if ("solid, dry".equals(item.getDisplay())) {
      return "buchner-funnel--dry-solid";
    }
    if (item.hasSolid()) {
      return "buchner-funnel--wet-solid";
    }
    if ("filter paper".equals(item.getDisplay())) {
      return "buchner-funnel--filter-paper";
    }
    return null;
  }

  private static boolean hasLiquid(adapter.viewmodel.ItemState item) {
    return volumeOf(item) > 0;
  }

  private static double volumeOf(adapter.viewmodel.ItemState item) {
    double ml = 0;
    for (double volume : item.getLayerVolumes()) {
      ml += volume;
    }
    return ml;
  }

  // A3: a cylinder of one solvent shows it in the glass: full (about 6 mL), part used (after the
  // pipette has drawn some), covered (ether) or cold (in the ice bath). Empty or mixed: none.
  private static String cylinderVariant(adapter.viewmodel.ItemState item) {
    boolean ether = item.getLayerPhases().contains("ORGANIC");
    boolean water = item.getLayerPhases().contains("AQUEOUS");
    if (ether == water) {
      return null;
    }
    String solvent = "water";
    if (ether) {
      solvent = "ether";
    }
    if (item.isCold()) {
      return "graduated-cylinder--cold-" + solvent;
    }
    if (ether && item.isCovered()) {
      return "graduated-cylinder--ether-covered";
    }
    if (volumeOf(item) >= FULL_CYLINDER_ML) {
      return "graduated-cylinder--" + solvent + "-full";
    }
    return "graduated-cylinder--" + solvent + "-part-used";
  }

  // A pipette holding one solvent shows it in the glass. Empty or both: none.
  private static String pipetteVariant(adapter.viewmodel.ItemState item) {
    boolean ether = item.getLayerPhases().contains("ORGANIC");
    boolean water = item.getLayerPhases().contains("AQUEOUS");
    if (ether && !water) {
      return "pasteur-pipette--ether";
    }
    if (water && !ether) {
      return "pasteur-pipette--water";
    }
    return null;
  }

  /**
   * Where the middle of a picture's bottom edge is, from its left, in its own pixels: the foot
   * of a cylinder or tube, so a wider picture of it (with a snowflake beside it) lines up.
   *
   * @param image a sprite picture
   * @return the x of the middle of its lowest row of paint
   */
  static double footCentre(Image image) {
    return FEET.computeIfAbsent(image, SpriteCatalog::findFoot);
  }

  private static double findFoot(Image image) {
    if (!(image instanceof java.awt.image.BufferedImage)) {
      return image.getWidth(null) / 2.0;
    }
    java.awt.image.BufferedImage picture = (java.awt.image.BufferedImage) image;
    for (int y = picture.getHeight() - 1; y >= 0; y--) {
      int first = -1;
      int last = -1;
      for (int x = 0; x < picture.getWidth(); x++) {
        if ((picture.getRGB(x, y) >>> 24) > 0) {
          if (first < 0) {
            first = x;
          }
          last = x;
        }
      }
      if (first >= 0) {
        return (first + last) / 2.0;
      }
    }
    return picture.getWidth() / 2.0;
  }

  private static Image load(String sprite) {
    try (InputStream in = SpriteCatalog.class.getResourceAsStream(
        "/sprites/" + sprite + ".png")) {
      return in == null ? null : ImageIO.read(in);
    } catch (IOException e) {
      return null;
    }
  }
}
