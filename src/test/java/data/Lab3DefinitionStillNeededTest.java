package data;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import entity.ApiType;
import entity.ItemFactory;
import entity.ItemTemplates;
import entity.Lab;
import entity.LabItem;
import entity.PasteurPipette;
import entity.UnknownSample;
import entity.Vec2;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Which items Lab 3 still needs, so "Put away" can't leave a later step stuck. */
class Lab3DefinitionStillNeededTest {

  // A1-A9 are steps 0-8, B1-B8 are 9-16
  private static final int A2 = 1;
  private static final int A3 = 2;
  private static final int A6 = 5;
  private static final int B1 = 9;
  private static final int B4 = 12;
  private static final int B5 = 13;
  private static final int B8 = 16;

  private final InMemoryLabDataAccessObject dataAccess = new InMemoryLabDataAccessObject(
      List.of(PreLab3Quiz.module()), () -> new UnknownSample('A', ApiType.ASPIRIN));

  /** The lab on a step, with one of each item that matters here. */
  private Lab on(int step) {
    String json = dataAccess.labJson.toJson(dataAccess.getLab())
        .replace("\"currentIndex\":0", "\"currentIndex\":" + step);
    Lab lab = dataAccess.readLab(json);
    for (String template : List.of("conical_tube", "test_tube", "cylinder", "watch_glass",
        "funnel", "pipette")) {
      lab.getBench().addItem(new ItemFactory().create(
          ItemTemplates.find(template).orElseThrow(), lab.getBench().nextId(template)),
          new Vec2(50, 50));
    }
    return lab;
  }

  private static boolean needs(Lab lab, String id) {
    LabItem item = lab.getBench().getItem(id);
    return Lab3Definition.stillNeeded(lab, item);
  }

  @Test
  void theTestTubeStaysUntilItsTippedOntoTheFunnel() {
    assertTrue(needs(on(A3), "test_tube-1"));          // A8 needs it, and no tray offers one
    assertTrue(needs(on(B1), "test_tube-1"));
    assertFalse(needs(on(B4), "test_tube-1"));         // B3 is done with it
  }

  @Test
  void itStaysEvenWhenTheTrayOffersANewOne() {
    // A2's tray has test tubes, but a new one wouldn't have the "aqueous" label, so putting the
    // labelled one away would undo A2
    assertTrue(needs(on(A2), "test_tube-1"));
  }

  @Test
  void theConicalTubeCylindersAndFunnelStayUntilTheirLastStep() {
    assertTrue(needs(on(A6), "conical_tube-1"));
    assertFalse(needs(on(B1), "conical_tube-1"));      // A9 was its last step
    assertTrue(needs(on(B4), "cylinder-1"));           // the cold rinses
    assertFalse(needs(on(B5), "cylinder-1"));
    assertTrue(needs(on(B5), "funnel-1"));             // B6 scrapes the solid off it
  }

  @Test
  void theWatchGlassStaysToTheEnd() {
    assertTrue(needs(on(B8), "watch_glass-1"));        // the IR uses the product on it
  }

  @Test
  void theMixingPipetteStaysUntilTheSecondWash() {
    Lab lab = on(A6);
    PasteurPipette pipette = (PasteurPipette) lab.getBench().getItem("pipette-1");
    pipette.markMixing("conical_tube-1", 4);           // A5's mixing pipette

    assertTrue(needs(lab, "pipette-1"));               // A7 has no pipette in its tray

    Lab later = on(B1);
    ((PasteurPipette) later.getBench().getItem("pipette-1")).markMixing("conical_tube-1", 4);
    assertFalse(needs(later, "pipette-1"));
  }

  @Test
  void anyOtherPipetteCanGo() {
    assertFalse(needs(on(A6), "pipette-1"));           // never mixed anything

    Lab lab = on(A6);
    ((PasteurPipette) lab.getBench().getItem("pipette-1")).markMixing("test_tube-1", 4);
    assertFalse(needs(lab, "pipette-1"));              // it pumped the test tube, not the conical
  }
}
