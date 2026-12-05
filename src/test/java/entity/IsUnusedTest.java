package entity;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** What counts as an untouched spare, so putting it away loses no progress. */
class IsUnusedTest {

  private static final Vec2 HERE = new Vec2(0, 0);

  private static Vessel tube() {
    return new Vessel("test_tube-1", ItemType.TEST_TUBE, HERE, 15, 8);
  }

  @Test
  void aFreshTubeIsUnusedAndAnythingDoneToItCounts() {
    assertTrue(tube().isUnused());

    Vessel filled = tube();
    filled.getMixture().add(Substances.WATER, 1);
    Vessel labelled = tube();
    labelled.setLabel("aqueous");
    Vessel covered = tube();
    covered.cover();
    Vessel cold = tube();
    cold.makeCold();
    Vessel stirred = tube();
    stirred.stir();
    Vessel holding = tube();
    holding.hold("conical_tube-1");
    for (Vessel used : new Vessel[] {filled, labelled, covered, cold, stirred, holding}) {
      assertFalse(used.isUnused());
    }
  }

  @Test
  void aFunnelWithPaperOrRinsesIsUsed() {
    assertTrue(new BuchnerFunnel("funnel-1", HERE, 10, 60).isUnused());
    BuchnerFunnel papered = new BuchnerFunnel("funnel-1", HERE, 10, 60);
    papered.addPaper();
    BuchnerFunnel rinsed = new BuchnerFunnel("funnel-1", HERE, 10, 60);
    rinsed.addRinse();
    assertFalse(papered.isUnused());
    assertFalse(rinsed.isUnused());
  }

  @Test
  void aClampedFlaskOrOneWithAFunnelIsUsedAndSoIsItsStand() {
    assertTrue(new FiltrationFlask("flask-1", HERE, 250, 150).isUnused());
    assertTrue(new ClampStand("clamp_stand-1", HERE).isUnused());

    FiltrationFlask clamped = new FiltrationFlask("flask-1", HERE, 250, 150);
    ClampStand stand = new ClampStand("clamp_stand-1", HERE);
    stand.clamp(clamped);
    FiltrationFlask withFunnel = new FiltrationFlask("flask-2", HERE, 250, 150);
    withFunnel.placeFunnel("funnel-1");
    assertFalse(clamped.isUnused());
    assertFalse(stand.isUnused());
    assertFalse(withFunnel.isUnused());
  }

  @Test
  void anEmptiedPipetteThatWasUsedIsNotUnused() {
    assertTrue(new PasteurPipette("pipette-1", HERE).isUnused());

    PasteurPipette dirty = new PasteurPipette("pipette-1", HERE);
    dirty.markUsed();
    PasteurPipette mixing = new PasteurPipette("pipette-1", HERE);
    mixing.markMixing("conical_tube-1");
    assertFalse(dirty.isUnused());
    assertFalse(mixing.isUnused());
  }

  @Test
  void anIceBathKeepsTheMinutesOfWhatWasTakenOut() {
    IceBath bath = new IceBath("ice_bath-1", HERE);
    assertTrue(bath.isUnused());

    Vessel tube = tube();
    bath.immerse(tube);
    assertFalse(bath.isUnused());                       // cooling now
    bath.advance(10);
    bath.release(tube.getId());
    assertFalse(bath.isUnused());                       // B2's minutes are still in it
  }
}
