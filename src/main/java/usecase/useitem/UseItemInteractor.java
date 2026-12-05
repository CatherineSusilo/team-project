package usecase.useitem;

import entity.Action;
import entity.ActionKind;
import entity.BuchnerFunnel;
import entity.IrSpectrometer;
import entity.ItemType;
import entity.Lab;
import entity.LabItem;
import entity.MeltingPointApp;
import entity.Mixture;
import entity.Operation;
import entity.Peak;
import entity.Range;
import entity.Scale;
import entity.StepStatus;
import entity.StirStep;
import entity.VacuumTap;
import entity.Vessel;
import java.io.UncheckedIOException;
import java.util.List;
import java.util.Locale;
import usecase.LabDataAccessInterface;
import usecase.LabStateMapper;

/**
 * Does something to one item: writes its label (LABEL), covers it (COVER), zeroes the scale
 * (TARE), puts filter paper in the funnel (ADD_PAPER), turns the vacuum on/off (VACUUM_ON /
 * VACUUM_OFF), stirs a tube (STIR), measures the melting point (START), scans the IR spectrum
 * (SCAN), labels one of its peaks (LABEL_PEAK) or skips an optional step (SKIP). It doesn't
 * judge whether a container's label is right; the step checks that (A2: CheckStep with
 * labelMatches). A peak label is judged here, like B7's guess: a wrong one isn't recorded.
 */
public class UseItemInteractor implements UseItemInputBoundary {
  private final LabDataAccessInterface dataAccess;
  private final UseItemOutputBoundary presenter;

  /**
   * Creates the interactor.
   *
   * @param dataAccess where the lab (and its bench) is kept
   * @param presenter receives the result
   */
  public UseItemInteractor(LabDataAccessInterface dataAccess,
      UseItemOutputBoundary presenter) {
    this.dataAccess = dataAccess;
    this.presenter = presenter;
  }

  @Override
  public void execute(UseItemInputData in) {
    // each operation finds the item it needs (a container for LABEL / COVER, the scale for
    // TARE), so one operation's lookup never blocks another
    Lab lab = dataAccess.getLab();
    if (in.getOperation() == Operation.LABEL) {
      label(lab, in);
    } else if (in.getOperation() == Operation.COVER) {
      cover(lab, in);
    } else if (in.getOperation() == Operation.TARE) {
      tare(lab, in);
    } else if (in.getOperation() == Operation.ADD_PAPER) {
      addPaper(lab, in);
    } else if (in.getOperation() == Operation.VACUUM_ON
        || in.getOperation() == Operation.VACUUM_OFF) {
      vacuum(lab, in);
    } else if (in.getOperation() == Operation.START) {
      start(lab, in);
    } else if (in.getOperation() == Operation.STIR) {
      stir(lab, in);
    } else if (in.getOperation() == Operation.SCAN) {
      scan(lab, in);
    } else if (in.getOperation() == Operation.LABEL_PEAK) {
      labelPeak(lab, in);
    } else if (in.getOperation() == Operation.SKIP) {
      skip(lab);
    } else {
      // CONFIRM gets handled with its ticket
      presenter.prepareFailView("That doesn't work yet.");
    }
  }

  // LABEL (A2, A3): write the text on a container's label.
  private void label(Lab lab, UseItemInputData in) {
    // find the item; labels only go on containers
    Vessel vessel = vesselOf(lab, in.getItemId());
    if (vessel == null) {
      presenter.prepareFailView("Pick a container.");
      return;
    }
    // an empty label isn't a label
    if (in.getText() == null || in.getText().isBlank()) {
      presenter.prepareFailView("Write something on the label.");
      return;
    }
    dataAccess.pushSnapshot();                      // before changing anything, so Undo can go back
    vessel.setLabel(in.getText().trim());           // " A " is stored as "A"
    finish(lab, in);
  }

  // COVER (A3): put the inverted beaker on top of a container, e.g. the ether cylinder.
  private void cover(Lab lab, UseItemInputData in) {
    Vessel vessel = vesselOf(lab, in.getItemId());
    if (vessel == null) {
      presenter.prepareFailView("Pick a container.");   // only containers get covered
      return;
    }
    dataAccess.pushSnapshot();
    vessel.cover();
    finish(lab, in);
  }

  // TARE (A4): zero the scale with what's on it, so the scoops of unknown are all it shows.
  private void tare(Lab lab, UseItemInputData in) {
    LabItem item = lab.getBench().getItem(in.getItemId());
    if (item == null || item.getType() != ItemType.SCALE) {
      presenter.prepareFailView("Use the scale's Tare button.");   // only the scale tares
      return;
    }
    dataAccess.pushSnapshot();
    ((Scale) item).tare(lab.getBench());           // the scale's display shows 0.000 now
    finish(lab, in);
  }

  // ADD_PAPER (B2/B3): put filter paper in the Büchner funnel before pouring onto it.
  private void addPaper(Lab lab, UseItemInputData in) {
    LabItem item = lab.getBench().getItem(in.getItemId());
    if (item == null || item.getType() != ItemType.BUCHNER_FUNNEL) {
      presenter.prepareFailView("Put the paper in the Büchner funnel.");   // only the funnel
      return;
    }
    dataAccess.pushSnapshot();
    ((BuchnerFunnel) item).addPaper();
    finish(lab, in);
  }

  // VACUUM_ON / VACUUM_OFF (B3, B5): turn the vacuum tap on or off.
  private void vacuum(Lab lab, UseItemInputData in) {
    LabItem item = lab.getBench().getItem(in.getItemId());
    if (item == null || item.getType() != ItemType.VACUUM_TAP) {
      presenter.prepareFailView("Use the vacuum tap.");   // only the tap turns the vacuum on
      return;
    }
    dataAccess.pushSnapshot();
    ((VacuumTap) item).setOn(in.getOperation() == Operation.VACUUM_ON);
    finish(lab, in);
  }

  // START (B7): melt some of the dried solid and record the range it melts over.
  private void start(Lab lab, UseItemInputData in) {
    LabItem item = lab.getBench().getItem(in.getItemId());
    if (item == null || item.getType() != ItemType.MELTING_POINT_APP) {
      presenter.prepareFailView("Use the melting point app.");   // only the app melts things
      return;
    }
    // the sample comes from a container, e.g. the watch glass weighed in B6
    Vessel sample = vesselOf(lab, in.getTargetId());
    Range range = null;
    if (sample != null) {
      // the solid on the funnel is wet until the vacuum has dried it (B5)
      boolean wet = sample instanceof BuchnerFunnel && !((BuchnerFunnel) sample).isDry();
      range = ((MeltingPointApp) item).measure(sample.getMixture(), wet);
    }
    if (range == null) {
      presenter.prepareFailView("Load some of your dried solid first.");   // no drug in it
      return;
    }
    dataAccess.pushSnapshot();
    lab.getRecord().setMeltingRange(range);         // it melts straight away
    finish(lab, in);
  }

  // SCAN (B8): scan some of the dried solid and record the peaks in its IR spectrum.
  private void scan(Lab lab, UseItemInputData in) {
    LabItem item = lab.getBench().getItem(in.getItemId());
    if (item == null || item.getType() != ItemType.IR_SPECTROMETER) {
      presenter.prepareFailView("Use the IR spectrometer.");   // only the spectrometer scans
      return;
    }
    // the sample comes from a container, e.g. the watch glass weighed in B6
    Vessel sample = vesselOf(lab, in.getTargetId());
    List<Peak> peaks = ((IrSpectrometer) item).scan(sample == null ? null : sample.getMixture());
    if (peaks.isEmpty()) {
      presenter.prepareFailView("Load some of your dried solid first.");   // no drug in it
      return;
    }
    dataAccess.pushSnapshot();
    lab.getRecord().setPeaks(peaks);
    finish(lab, in);
  }

  // LABEL_PEAK (B8): name the bond behind one peak. The target is the peak's wavenumber, e.g.
  // "1750", and the text is the label. A wrong label gets a hint and isn't recorded (like B7).
  private void labelPeak(Lab lab, UseItemInputData in) {
    LabItem item = lab.getBench().getItem(in.getItemId());
    if (item == null || item.getType() != ItemType.IR_SPECTROMETER) {
      presenter.prepareFailView("Use the IR spectrometer.");   // peaks are on its screen
      return;
    }
    List<Peak> peaks = lab.getRecord().getPeaks();
    if (peaks.isEmpty()) {
      presenter.prepareFailView("Scan the sample first.");
      return;
    }
    Peak peak = peakAt(peaks, in.getTargetId());
    if (peak == null) {
      presenter.prepareFailView("Pick a peak.");
      return;
    }
    if (in.getText() == null || in.getText().isBlank()) {
      presenter.prepareFailView("Pick a label for the peak.");
      return;
    }
    String label = in.getText().trim();
    if (!label.equals(peak.getCorrectLabel())) {
      // e.g. "The peak at 1750 cm⁻¹ isn't O-H (carboxylic acid). Try again."
      presenter.prepareFailView(String.format(Locale.ROOT,
          "The peak at %.0f cm⁻¹ isn't %s. Try again.", peak.getWavenumber(), label));
      return;
    }
    dataAccess.pushSnapshot();
    lab.getRecord().setPeakLabel(peak.getWavenumber(), label);
    finish(lab, in);
  }

  // SKIP (B8): skip an optional step. It isn't a bench action, so no step or mistake rule sees
  // it. B8 is the last step, so nothing moves; what Skip IR leads to is up to the screen.
  private void skip(Lab lab) {
    final int before = lab.getCurrentIndex();
    if (!lab.skip()) {
      presenter.prepareFailView("Only optional steps can be skipped.");
      return;
    }
    presenter.prepareSuccessView(new UseItemOutputData(LabStateMapper.from(lab)));
    // the skip already happened; a failed write is only reported, never redone. Each call is
    // tried on its own, so a failed saveLab still leaves the new step's marker (like Next).
    boolean saved = true;
    try {
      dataAccess.saveLab(lab);
    } catch (UncheckedIOException e) {
      saved = false;
    }
    if (lab.getCurrentIndex() != before) {
      try {
        // the bench as the new step starts, so Prev can come back to exactly this
        dataAccess.markStepStart(lab.getCurrentIndex());
      } catch (UncheckedIOException e) {
        saved = false;
      }
    }
    if (!saved) {
      presenter.prepareFailView("Done, but your progress couldn't be saved.");
    }
  }

  // The peak at this wavenumber (written like "1750"), or null if there isn't one.
  private static Peak peakAt(List<Peak> peaks, String wavenumber) {
    if (wavenumber == null) {
      return null;
    }
    try {
      double at = Double.parseDouble(wavenumber.trim());
      for (Peak peak : peaks) {
        if (peak.getWavenumber() == at) {
          return peak;
        }
      }
    } catch (NumberFormatException e) {
      // not a number, so not a peak
    }
    return null;
  }

  // STIR (B1): the stir rod dropped on a tube stirs it once. Each stir mixes it fully, so after
  // the HCl the drug comes out as a solid right away. Only those stirs count towards B1's 5:
  // stirring before the HCl (or in an earlier step) mixes the tube but isn't counted.
  private void stir(Lab lab, UseItemInputData in) {
    Vessel vessel = vesselOf(lab, in.getItemId());
    if (vessel == null || vessel.getType() != ItemType.TEST_TUBE) {
      presenter.prepareFailView("Stir the test tube.");   // only the test tube gets stirred (B1)
      return;
    }
    if (vessel.getMixture().totalVolume() == 0) {
      presenter.prepareFailView("There's nothing to stir yet.");
      return;
    }
    dataAccess.pushSnapshot();
    vessel.getMixture().mix(Mixture.FULL_MIX);     // at pH 1 the drug turns solid
    boolean counts = StirStep.bringsDrugOut(vessel);
    if (counts) {
      vessel.stir();                                // B1 counts the stirs with the HCl in
    }
    boolean saved = finish(lab, in);
    // it mixed, but say why the count didn't go up, rather than leave the student guessing. Only
    // on a step that counts stirs (B1), and not over a mistake's hint or a failed save's warning
    if (!counts && saved && lab.status() != StepStatus.MISTAKE
        && lab.currentStep().stirGoal() > 0) {
      presenter.prepareFailView("No solid yet, so that stir doesn't count. Stir once the HCl "
          + "is in.");
    }
  }

  // After a change: the steps and mistake rules see the action, the lab is saved, and the
  // screen gets the whole lab (the label tape, the cover, the scale's number, the step).
  private boolean finish(Lab lab, UseItemInputData in) {
    String text = "";
    if (in.getText() != null) {
      text = in.getText();
    }
    lab.record(new Action(ActionKind.USE, in.getItemId(), in.getTargetId(), 0,
        in.getOperation(), text));
    presenter.prepareSuccessView(new UseItemOutputData(LabStateMapper.from(lab)));
    try {
      dataAccess.saveLab(lab);
    } catch (UncheckedIOException e) {
      // the change already happened; only writing the save file failed, so don't redo it
      presenter.prepareFailView("Done, but your progress couldn't be saved.");
      return false;
    }
    return true;
  }

  // The container with this id on the bench, or null if it isn't one.
  private static Vessel vesselOf(Lab lab, String id) {
    LabItem item = lab.getBench().getItem(id);
    if (item instanceof Vessel) {
      return (Vessel) item;
    }
    return null;
  }
}
