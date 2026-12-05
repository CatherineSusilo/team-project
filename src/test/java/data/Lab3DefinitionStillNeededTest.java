package data;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import entity.ApiType;
import entity.BuchnerFunnel;
import entity.IceBath;
import entity.ItemFactory;
import entity.ItemTemplates;
import entity.Lab;
import entity.LabItem;
import entity.PasteurPipette;
import entity.UnknownSample;
import entity.Vec2;
import entity.Vessel;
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
  void anUntouchedSpareCanGo() {
    // a second test tube dragged out by mistake in A3: it would otherwise stay until B3, and
    // could be the one A8 checks instead of the one with the aqueous layer
    Lab lab = on(A3);
    Vessel used = (Vessel) lab.getBench().getItem("test_tube-1");
    used.setLabel("aqueous");
    lab.getBench().addItem(new ItemFactory().create(ItemTemplates.find("test_tube")
        .orElseThrow(), lab.getBench().nextId("test_tube")), new Vec2(50, 50));

    assertFalse(needs(lab, "test_tube-2"));            // the spare can go
    assertTrue(needs(lab, "test_tube-1"));             // the labelled one stays
  }

  @Test
  void theLastOneStaysEvenUntouched() {
    assertTrue(needs(on(A3), "test_tube-1"));          // no later tray offers another
  }

  @Test
  void bothCylindersStay() {
    Lab lab = on(A3);
    lab.getBench().addItem(new ItemFactory().create(ItemTemplates.find("cylinder")
        .orElseThrow(), lab.getBench().nextId("cylinder")), new Vec2(50, 50));
    assertTrue(needs(lab, "cylinder-2"));              // water and ether each need one

    lab.getBench().addItem(new ItemFactory().create(ItemTemplates.find("cylinder")
        .orElseThrow(), lab.getBench().nextId("cylinder")), new Vec2(50, 50));
    assertFalse(needs(lab, "cylinder-3"));             // a third is a spare
  }

  @Test
  void aUsedIceBathIsNoSpare() {
    Lab lab = on(B1);
    for (int i = 0; i < 2; i++) {
      lab.getBench().addItem(new IceBath(lab.getBench().nextId("ice_bath"), new Vec2(50, 50)),
          new Vec2(50, 50));
    }
    IceBath used = (IceBath) lab.getBench().getItem("ice_bath-1");
    used.immerse((Vessel) lab.getBench().getItem("test_tube-1"));
    used.advance(10);                                  // B2's minutes
    used.release("test_tube-1");                       // taken out, but the minutes stay

    assertTrue(needs(lab, "ice_bath-1"));
    assertFalse(needs(lab, "ice_bath-2"));             // never used, so it can go
  }

  @Test
  void aBathThatOnlyHadATubeDippedInIsStillASpare() {
    Lab lab = on(B1);
    for (int i = 0; i < 2; i++) {
      lab.getBench().addItem(new IceBath(lab.getBench().nextId("ice_bath"), new Vec2(50, 50)),
          new Vec2(50, 50));
    }
    IceBath dipped = (IceBath) lab.getBench().getItem("ice_bath-2");
    dipped.immerse((Vessel) lab.getBench().getItem("test_tube-1"));
    dipped.release("test_tube-1");                     // no time passed; the tube keeps "cold"

    assertFalse(needs(lab, "ice_bath-2"));
  }

  @Test
  void anUntouchedSpareOfTheFiltrationSetOrWatchGlassCanGo() {
    Lab lab = on(B1);
    for (String template : List.of("funnel", "flask", "clamp_stand", "watch_glass")) {
      for (int i = 0; i < 2; i++) {
        lab.getBench().addItem(new ItemFactory().create(ItemTemplates.find(template)
            .orElseThrow(), lab.getBench().nextId(template)), new Vec2(50, 50));
      }
    }
    for (String spare : List.of("funnel-2", "flask-2", "clamp_stand-2", "watch_glass-2")) {
      assertFalse(needs(lab, spare), spare);
    }
    ((BuchnerFunnel) lab.getBench().getItem("funnel-2")).addPaper();
    assertTrue(needs(lab, "funnel-2"));                // with paper in, it's no spare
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
