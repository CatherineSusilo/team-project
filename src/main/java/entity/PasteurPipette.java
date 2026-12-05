package entity;

/**
 * A Pasteur pipette. It is considered a vessel.
 * It remembers whether it is still clean. The lab manual says not to reuse a dirty
 * pipette: one pipette per solvent so the stocks aren't contaminated (A3), a new pipette for
 * mixing (A5), and a new, dry one for the ether rinse (B4). A used pipette can carry leftover
 * liquid into the wrong place, so the app shows it as used and flags it if the student
 * reuses it where a new one is needed.
 */
public class PasteurPipette extends Vessel {
  // The most a pipette holds, in mL
  public static final double CAPACITY_ML = 2.0;

  private boolean clean = true;
  private String mixingTubeId;        // the tube this pipette is mixing (A5, A7), or null
  private int firstUsedStep;          // the step it was first used in (B4 needs a new one)
  private boolean drewWater;          // it has held water, even if it was emptied since (A3)
  private boolean drewEther;          // it has held ether, even if it was emptied since (A3)

  /**
   * Creates a new, clean, empty pipette.
   *
   * @param id a unique id, e.g. "pipette-1"
   * @param position where it sits on the bench
   */
  public PasteurPipette(String id, Vec2 position) {
    super(id, ItemType.PIPETTE, position, CAPACITY_ML, 0);
  }

  public boolean isClean() {
    return clean;
  }

  /**
   * Whether it's untouched: empty, clean, never mixing a tube and never used to draw water or
   * ether.
   *
   * @return true if it's untouched
   */
  @Override
  public boolean isUnused() {
    return super.isUnused() && clean && mixingTubeId == null && !drewWater && !drewEther;
  }

  /** Marks it used, in a step before any that needs a new pipette. */
  public void markUsed() {
    markUsed(0);
  }

  /**
   * Marks it used. The first step it's used in is remembered, so a step that needs a new
   * pipette (B4) can tell one taken out for it from one left over from an earlier step.
   *
   * @param stepIndex the step the student is on
   */
  public void markUsed(int stepIndex) {
    if (clean) {
      firstUsedStep = stepIndex;
    }
    clean = false;
  }

  /**
   * Whether it was used in a step before this one, so it isn't new for this step.
   *
   * @param stepIndex the step the student is on
   * @return true if it was already used before this step
   */
  public boolean wasUsedBefore(int stepIndex) {
    return !clean && firstUsedStep < stepIndex;
  }

  /**
   * Remembers which solvents it holds now, so a pipette that drew water, was emptied, then
   * drew ether is still known to have held both ("one pipette per solvent", A3).
   */
  public void noteSolvents() {
    for (Layer layer : getMixture().getLayers()) {
      if (layer.getVolume() > 0 && layer.getPhase() == Phase.AQUEOUS) {
        drewWater = true;
      }
      if (layer.getVolume() > 0 && layer.getPhase() == Phase.ORGANIC) {
        drewEther = true;
      }
    }
  }

  /**
   * Whether it has held both water and ether at some point, even if not at the same time.
   *
   * @return true if it has drawn both solvents
   */
  public boolean hasDrawnBothSolvents() {
    return drewWater && drewEther;
  }

  /**
   * Records a pump in this tube. Only a new pipette becomes that tube's mixing pipette, so an
   * ether or water pipette never does.
   *
   * @param tubeId the tube being mixed
   */
  public void markMixing(String tubeId) {
    markMixing(tubeId, 0);
  }

  /**
   * Records a pump in this tube, on this step (see {@link #markMixing(String)}).
   *
   * @param tubeId the tube being mixed
   * @param stepIndex the step the student is on
   */
  public void markMixing(String tubeId, int stepIndex) {
    if (clean) {
      mixingTubeId = tubeId;
    }
    markUsed(stepIndex);
  }

  /**
   * Whether this pipette may mix this tube: it's new, or it's already the one mixing it (A5, A7).
   *
   * @param tubeId the tube to mix
   * @return true if it's new or already mixing this tube
   */
  public boolean canMix(String tubeId) {
    return clean || tubeId.equals(mixingTubeId);
  }

  /**
   * The tube this pipette mixes, kept from A5 to A9.
   *
   * @return the tube's id, or null if it has never mixed one
   */
  public String getMixingTubeId() {
    return mixingTubeId;
  }
}
