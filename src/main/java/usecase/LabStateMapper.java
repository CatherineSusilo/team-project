package usecase;

import entity.BuchnerFunnel;
import entity.IrSpectrometer;
import entity.Lab;
import entity.LabItem;
import entity.LabRecord;
import entity.LabStep;
import entity.Layer;
import entity.Peak;
import entity.Range;
import entity.RecoveryCalculator;
import entity.Scale;
import entity.StepStatus;
import entity.StockBottle;
import entity.Substance;
import entity.Substances;
import entity.TemplateItem;
import entity.UnknownSample;
import entity.VacuumTap;
import entity.Vessel;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Turns the lab into the data every lab view update carries.
 */
public final class LabStateMapper {

  private LabStateMapper() {
  }

  // B2-B5: what the funnel shows: its filter paper, then the solid on it, wet until it has
  // dried under the vacuum. "" without paper, so it says what's in it as usual.
  private static String funnelDisplay(BuchnerFunnel funnel, boolean hasSolid) {
    if (!funnel.hasPaper()) {
      return "";
    }
    if (!hasSolid) {
      return "filter paper";
    }
    if (funnel.isDry()) {
      return "solid, dry";
    }
    return "solid, wet";
  }

  /**
   * Describes one item: where it is, what is written on it and, for a vessel or a scale, what
   * the screen needs to pick its picture.
   */
  private static ItemData describe(LabItem item, Lab lab) {
    String label = item instanceof Vessel ? ((Vessel) item).getLabel()
        : item instanceof TemplateItem ? ((TemplateItem) item).getLabel() : "";
    List<String> phases = new ArrayList<>();
    List<Double> volumes = new ArrayList<>();
    boolean hasSolid = false;
    boolean settled = true;
    boolean covered = false;
    boolean cold = false;
    String display = "";
    double ph = 7;
    String substance = "";
    Map<String, Integer> drops = new HashMap<>();
    if (item instanceof Vessel) {
      Vessel vessel = (Vessel) item;
      for (Layer layer : vessel.getMixture().getLayers()) {
        phases.add(layer.getPhase().name());
        volumes.add(layer.getVolume());
        if (!layer.getSolids().isEmpty()) {
          hasSolid = true;
        }
      }
      settled = vessel.getMixture().isSettled();
      covered = vessel.isCovered();
      cold = vessel.isCold();
      ph = vessel.getMixture().getPh();
      // the drop counter starts from these, so 15 drops then 8 more reads 23, not 8
      for (Substance reagent : List.of(Substances.NAOH, Substances.HCL)) {
        long count = Math.round(vessel.getMixture().amountOf(reagent) / StockBottle.DROP_ML);
        if (count > 0) {
          drops.put(reagent.getFormula(), (int) count);
        }
      }
      if (item instanceof BuchnerFunnel) {
        display = funnelDisplay((BuchnerFunnel) item, hasSolid);
      }
    } else if (item instanceof Scale) {
      display = ((Scale) item).display(lab.getBench());
    } else if (item instanceof VacuumTap) {
      display = "off";                       // the screen shows the tap open or closed
      if (((VacuumTap) item).isOn()) {
        display = "on";
      }
    } else if (item instanceof StockBottle) {
      substance = ((StockBottle) item).getSubstance().getFormula();    // e.g. "HCl"
    }
    return new ItemData(item.getId(), item.getType().name(), label,
        item.getPosition().getX(), item.getPosition().getY(), phases, volumes, hasSolid,
        settled, covered, cold, display, ph, substance, drops,
        item instanceof Vessel ? ((Vessel) item).getStirCount() : 0);
  }

  /**
   * Writes a melting range the way the screen shows it, e.g. "135-136 °C".
   *
   * @param range the measured range, or null if it hasn't been measured
   * @return the text, or "" if there is no range yet
   */
  public static String meltingRange(Range range) {
    if (range == null) {
      return "";
    }
    return String.format(Locale.ROOT, "%.0f-%.0f °C", range.getLo(), range.getHi());
  }

  /**
   * Writes the B6 percent recovery the way the screen shows it, e.g. "75.0%". The solid is the
   * watch glass with the solid (B6) minus the empty glass (B5), out of the unknown weighed in A4.
   *
   * @param record the lab's results so far
   * @return the text, or "" until the glass with the solid weighs more than it did empty
   */
  public static String percentRecovery(LabRecord record) {
    if (!isWeighed(record)) {
      return "";
    }
    return String.format(Locale.ROOT, "%.1f%%", recovered(record));
  }

  /**
   * Writes the B6 warning to show with the percent recovery. More than 100% means the solid
   * weighs more than the unknown it came from, usually because it is still wet.
   *
   * @param record the lab's results so far
   * @return "Over 100%: is the solid fully dry?", or "" if the recovery isn't over 100%
   */
  public static String recoveryWarning(LabRecord record) {
    if (isWeighed(record) && recovered(record) > 100) {
      return "Over 100%: is the solid fully dry?";
    }
    return "";
  }

  // The product is weighed: the glass with the solid weighs more than it did empty.
  private static boolean isWeighed(LabRecord record) {
    return record.getStartMassG() > 0 && record.getWatchGlassMassG() > 0
        && record.getFinalMassG() > record.getWatchGlassMassG();
  }

  // The percent recovery, rounded to 0.1 (only once the product is weighed).
  private static double recovered(LabRecord record) {
    return new RecoveryCalculator().percentRecovery(record.getStartMassG(),
        record.getFinalMassG() - record.getWatchGlassMassG());
  }

  /**
   * Describes the lab as it is now.
   *
   * @param lab the lab to describe
   * @return its state
   */
  public static LabStateData from(Lab lab) {
    LabStep step = lab.currentStep();
    StepStatus status = lab.status();
    List<ItemData> items = new ArrayList<>();
    for (LabItem item : lab.getBench().getItems()) {
      items.add(describe(item, lab));
    }
    List<String> titles = new ArrayList<>();
    for (LabStep each : lab.getSteps()) {
      titles.add(each.getTitle());
    }
    boolean nextLocked = status != StepStatus.COMPLETE || !lab.hasNextStep();
    return new LabStateData(lab.getCurrentIndex(), lab.getStepCount(), titles,
        step.getTitle(), withBatch(lab, step.getInstruction()), status,
        withBatch(lab, lab.message()), nextLocked,
        lab.getCurrentIndex() == 0, step.getTrayTemplates(), items, step.waitMinutes(lab),
        step.stirGoal(), meltingRange(lab.getRecord().getMeltingRange()),
        percentRecovery(lab.getRecord()), recoveryWarning(lab.getRecord()),
        peaks(lab.getRecord()), IrSpectrometer.labelChoices(), batchOf(lab.getUnknown()),
        apiOf(lab.getUnknown()), lab.getRecord().isGuessCorrect());
  }

  // The End screen's batch letter; a save with no unknown still loads.
  private static char batchOf(UnknownSample unknown) {
    return unknown == null ? ' ' : unknown.getBatch();
  }

  // The End screen's drug name, e.g. "Aspirin"; "" if there is no unknown.
  private static String apiOf(UnknownSample unknown) {
    return unknown == null ? "" : UnknownSample.drugOf(unknown.getApi()).getName();
  }

  // e.g. A2's "Label the conical tube {batch}" shows the student's own letter. A save with no
  // unknown still loads, so the screen says "A or B" rather than failing on every redraw.
  private static String withBatch(Lab lab, String text) {
    UnknownSample unknown = lab.getUnknown();
    if (unknown == null) {
      return text.replace(UnknownSample.BATCH, "A or B");
    }
    return unknown.fillIn(text);
  }

  // B8: each scanned peak with the label the student gave it ("" if none yet).
  private static List<PeakData> peaks(LabRecord record) {
    List<PeakData> peaks = new ArrayList<>();
    for (Peak peak : record.getPeaks()) {
      peaks.add(new PeakData(peak.getWavenumber(), record.getPeakLabel(peak.getWavenumber())));
    }
    return peaks;
  }
}
