package data;

import entity.Action;
import entity.ActionKind;
import entity.AddReagentStep;
import entity.AddSolventStep;
import entity.AmountRule;
import entity.Bench;
import entity.BuchnerFunnel;
import entity.CheckStep;
import entity.CrossContaminationRule;
import entity.EarlyHclRule;
import entity.EtherInAqueousRule;
import entity.EtherInWaterCylinderRule;
import entity.FilterPaperRule;
import entity.FilterStep;
import entity.FiltrationFlask;
import entity.ItemFactory;
import entity.ItemTemplates;
import entity.ItemType;
import entity.Lab;
import entity.LabItem;
import entity.LabStep;
import entity.LabelRule;
import entity.Layer;
import entity.MistakeRule;
import entity.MixStep;
import entity.Mixture;
import entity.MultiPartStep;
import entity.NewPipetteRule;
import entity.Operation;
import entity.OrderRule;
import entity.PasteurPipette;
import entity.Peak;
import entity.Phase;
import entity.PrecipitateStep;
import entity.Range;
import entity.RecordField;
import entity.RinseDrawRule;
import entity.SeparateLayersStep;
import entity.StirRodRule;
import entity.StirStep;
import entity.Substances;
import entity.TareRule;
import entity.TimerStep;
import entity.UnknownSample;
import entity.UnsettledDrawRule;
import entity.Vec2;
import entity.Vessel;
import entity.WashWaterRule;
import entity.WeighStep;
import entity.WrongTargetRule;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

/**
 * Builds Lab 3 (the extraction lab): its seventeen steps and the starting bench.
 *
 * <p>Every step is a stub for now: it is done once the equipment it needs is on the bench.
 * Each step's own rules replace its stub as its ticket is built.
 */
public final class Lab3Definition {

  private static final String NEED_IT = "Drag what you need from the tray onto the bench.";

  // The student's batch letter, filled in when a step is shown (A1, A2).
  private static final String BATCH = UnknownSample.BATCH;

  // A5: pipette pumps so most of the solid dissolves (lab manual: about 1 minute).
  private static final int A5_MIXES = 15;

  // A9: the water in both tubes once the second wash is in. A5 gives at most 2.5 mL (the NaOH
  // drops add no volume), so 3 mL or more means at least 0.5 mL of wash water was added.
  private static final double WASHED_WATER_ML = 3;

  /** B1: how many times the test tube is stirred. The step's text and its check both use it. */
  public static final int B1_STIRS = 5;

  // The last step each item is used in (A1-A9 are steps 0-8, B1-B8 are 9-16). Until then it
  // can't be put away: no later tray offers it again, and a new one wouldn't have its progress
  // (A2's label, B2's minutes in the ice bath). Only an untouched spare can go (stillNeeded).
  // The conical tube until the A9 wash, the test tube until it's tipped onto the funnel (B3),
  // the cylinders and ice bath until the cold rinses (B4), the stand and flask until the vacuum
  // drying (B5), the funnel until the solid is scraped off it (B6), and the watch glass until
  // the IR (B8).
  private static final Map<String, Integer> LAST_NEEDED = Map.of("conical_tube", 8,
      "test_tube", 11, "cylinder", 12, "ice_bath", 12, "clamp_stand", 13, "flask", 13,
      "funnel", 14, "watch_glass", 16);
  // How many of an item the steps need at once: both cylinders (water, ether), one of the rest.
  private static final Map<String, Integer> NEEDED_AT_ONCE = Map.of("cylinder", 2);
  // A9: the mixing pipette is kept from A5 until the second wash is mixed.
  private static final int LAST_MIXING_STEP = 8;

  private Lab3Definition() {
  }

  /**
   * Whether an item is still needed by this or a later step, so it can't be put away yet. That
   * holds even when the tray offers another one, since the new one wouldn't have the old one's
   * progress (e.g. A2's "aqueous" label). An untouched spare can go, as long as enough of them
   * stay: a second test tube dragged out by mistake would otherwise sit there until B3, and
   * could even be the one a step checks.
   *
   * @param lab the lab, on its current step
   * @param item the item the student wants to put away
   * @return true if the item has to stay on the bench
   */
  public static boolean stillNeeded(Lab lab, LabItem item) {
    int step = lab.getCurrentIndex();
    if (item instanceof PasteurPipette && step <= LAST_MIXING_STEP) {
      // only the conical tube's mixing pipette may mix it again (A5-A9); one that pumped some
      // other tube can go
      String mixing = ((PasteurPipette) item).getMixingTubeId();
      return mixing != null && "conical_tube".equals(Bench.templateIdOf(mixing));
    }
    String template = Bench.templateIdOf(item.getId());
    Integer last = LAST_NEEDED.get(template);
    if (last == null || step > last) {
      return false;
    }
    return !item.isUnused()
        || lab.getBench().countOf(template) <= NEEDED_AT_ONCE.getOrDefault(template, 1);
  }

  /**
   * Builds a new lab at its first step.
   *
   * @param unknown the student's unknown sample
   * @return the lab, with the unknown sample's vial on the bench
   */
  public static Lab create(UnknownSample unknown) {
    Bench bench = new Bench();
    String vialId = bench.nextId("unknown_vial");
    bench.addItem(new ItemFactory().create(ItemTemplates.find("unknown_vial").orElseThrow(),
        vialId), new Vec2(90, 380));
    return new Lab(steps(), rules(), bench, unknown);
  }

  /**
   * Lists the mistake rules, in the order they are asked: the specific ones first, so their
   * hint wins over the general {@link OrderRule}. This is also what a lab restored from a save
   * gets its rules back from.
   *
   * @return the mistake rules
   */
  public static List<MistakeRule> rules() {
    // B1, the first step where HCl is allowed, is step 9 (A1-A9 are 0-8); A9 is step 8 and B4
    // is step 12.
    return List.of(new EarlyHclRule(9),
        new WashWaterRule(8, Lab3Definition::secondWashAdded), new WrongTargetRule(),
        new NewPipetteRule(12), new RinseDrawRule(12),
        new LabelRule(), new EtherInWaterCylinderRule(), new FilterPaperRule(),
        new EtherInAqueousRule(), new TareRule(), new UnsettledDrawRule(),
        new StirRodRule(), new CrossContaminationRule(),
        new AmountRule(), new OrderRule());
  }

  /**
   * Lists the steps, in order. This is also what a lab restored from a save gets its steps
   * back from.
   *
   * @return the seventeen steps
   */
  public static List<LabStep> steps() {
    List<LabStep> steps = new ArrayList<>();
    // A1: a prompt to write the batch letter in the notebook; nothing to check, so it's done
    // straight away (the notebook is free text, and the prof wants completion, not grading).
    // BATCH becomes the student's own letter when the step is shown (LabStateMapper).
    steps.add(new CheckStep(steps.size(), "A1 Record the unknown",
        "Record your batch letter, " + BATCH + ", in your notebook.",
        "Write your batch letter, " + BATCH + ", in your notebook, then press Next.", List.of(),
        false, lab -> true, Lab3Definition::isBenchAction));
    // A2: the conical tube says the batch letter and the test tube says "aqueous"
    steps.add(new CheckStep(steps.size(), "A2 Label the tubes",
        "Label the conical tube \"" + BATCH + "\" and the test tube \"aqueous\".",
        "Right-click a tube and choose Write a label. Label the conical tube \"" + BATCH
            + "\" and the test tube \"aqueous\".",
        List.of("conical_tube", "test_tube"), false, Lab3Definition::tubesLabelled,
        Lab3Definition::isSetupAction));
    // A3: two cylinders labelled water and ether, 5-7 mL in each, and the ether covered
    steps.add(new MultiPartStep(steps.size(), "A3 Set up the cylinders",
        "Label two graduated cylinders and measure about 6 mL each of water and ether. "
            + "Cover the ether.",
        "Label one cylinder \"water\" and one \"ether\", pour about 6 mL into each, then "
            + "cover the ether.",
        List.of("cylinder", "water_bottle", "ether_bottle"), false,
        List.of(new CheckStep(steps.size(), "", "", "", List.of(), false,
                Lab3Definition::cylindersLabelled, Lab3Definition::isFillAction),
            new AddSolventStep(ItemType.GRADUATED_CYLINDER, Substances.WATER, new Range(5, 7)),
            new AddSolventStep(ItemType.GRADUATED_CYLINDER, Substances.ETHER, new Range(5, 7)),
            new CheckStep(steps.size(), "", "", "", List.of(), false,
                Lab3Definition::etherCovered, Lab3Definition::isSetupAction))));
    // A4: 0.190-0.210 g of the unknown in the conical tube, weighed in its beaker on the tared
    // scale; the reading is the start mass for B6's % recovery
    steps.add(new MultiPartStep(steps.size(), "A4 Weigh the sample",
        "Weigh 0.200 g of the unknown into the conical tube on the tared scale.",
        "Put the conical tube in a beaker on the scale, press Tare, then scoop about 0.200 g of "
            + "the unknown into the tube.",
        List.of("beaker", "scale"), false,
        List.of(new WeighStep(RecordField.START, new Range(0.190, 0.210)))));
    // A5: about 4 mL ether and 2 mL water in the conical tube (from the A3 cylinders), then 15
    // pumps with a new pipette so most of the solid dissolves
    steps.add(new MultiPartStep(steps.size(), "A5 Dissolve in the solvents",
        "Add 4 mL ether and 2 mL water to the conical tube and mix with a pipette.",
        "Use a pipette to move about 4 mL of ether and 2 mL of water from the cylinders into "
            + "the conical tube, then mix it 15 times with a new pipette. Keep this mixing "
            + "pipette: you'll use it to mix and move the layers until A9.",
        List.of("pipette"), false,
        List.of(new AddSolventStep(ItemType.CONICAL_TUBE, Substances.ETHER, new Range(3.5, 4.5)),
            new AddSolventStep(ItemType.CONICAL_TUBE, Substances.WATER, new Range(1.5, 2.5)),
            new MixStep(ItemType.CONICAL_TUBE, A5_MIXES))));
    // A6: 10 drops of NaOH straight from the bottle into the conical tube
    steps.add(new MultiPartStep(steps.size(), "A6 Add NaOH",
        "Add 10 drops of 3 M NaOH to the conical tube.",
        "Add 10 drops of NaOH from the bottle to the conical tube.",
        List.of("naoh_bottle"), false,
        List.of(new AddReagentStep(ItemType.CONICAL_TUBE, Substances.NAOH, 10))));
    // A7: 30 pumps with the same pipette, after the NaOH, so all the solid dissolves
    steps.add(new MultiPartStep(steps.size(), "A7 Mix",
        "Mix about 30 times with the same pipette until all the solid dissolves.",
        "Mix the conical tube 30 times with the pipette you mixed with in A5.",
        List.of(), false,
        List.of(new MixStep(ItemType.CONICAL_TUBE, Mixture.FULL_MIX))));
    // A8: the layers settle (1 minute), then at least 80% of the water goes into the test tube,
    // with the same pipette as A7 (lab manual: "the same Pasteur pipette as the previous step")
    steps.add(new MultiPartStep(steps.size(), "A8 Separate the layers",
        "Let the layers settle, then move the aqueous layer to the test tube with the same "
            + "pipette you mixed with.",
        "Wait for the layers to separate, then use your mixing pipette to move the bottom "
            + "(water) layer into the test tube. Leave a little behind so no ether comes along.",
        List.of("pipette"), false,
        List.of(new TimerStep(ItemType.CONICAL_TUBE, Mixture.SETTLE_MINUTES),
            new SeparateLayersStep(ItemType.CONICAL_TUBE, ItemType.TEST_TUBE, 0.8))));
    // A9: about 2 mL more water in the conical tube, mixed 30 times, left to settle, then the
    // water layer combined with the first one in the test tube
    steps.add(new MultiPartStep(steps.size(), "A9 Second wash",
        "Add about 2 mL water, mix, let it settle, and combine the aqueous layers.",
        "Add about 2 mL of water from your water cylinder to the conical tube, mix it 30 times "
            + "with your mixing pipette, wait for the layers to separate, then move the bottom "
            + "(water) layer into the test tube. Too much? Undo and add about 2 mL.",
        List.of("pipette"), false,
        List.of(new CheckStep(steps.size(), "", "", "", List.of(), false,
                Lab3Definition::secondWashAdded, Lab3Definition::isBenchAction),
            new MixStep(ItemType.CONICAL_TUBE, Mixture.FULL_MIX),
            new TimerStep(ItemType.CONICAL_TUBE, Mixture.SETTLE_MINUTES),
            new SeparateLayersStep(ItemType.CONICAL_TUBE, ItemType.TEST_TUBE, 0.8))));
    // B1: 20 drops of HCl in the test tube, then stirred 5 times so the drug comes out as a solid
    steps.add(new MultiPartStep(steps.size(), "B1 Acidify",
        "Add 20 drops of HCl to the test tube and stir " + B1_STIRS + " times.",
        "Add 20 drops of HCl to the test tube, then stir it " + B1_STIRS + " times with the stir "
            + "rod. Only stirs after the HCl count, once the solid starts to come out.",
        List.of("hcl_bottle", "stir_rod"), false,
        List.of(new AddReagentStep(ItemType.TEST_TUBE, Substances.HCL, 20),
            new StirStep(steps.size(), B1_STIRS, Lab3Definition::isSetupAction))));
    // B2: the test tube cools for 10 minutes, both cylinders go in the ice bath, and the
    // filtration is set up, in any order (the lab manual's time-saving tips)
    steps.add(new MultiPartStep(steps.size(), "B2 Ice bath and filtration setup",
        "Cool the test tube in the ice bath for 10 minutes. Meanwhile, cool both cylinders "
            + "and set up the filtration.",
        "Put the test tube and both cylinders in the ice bath. You need about 2 mL of water and "
            + "1 mL of ether, so top the cylinders up from the bottles if they're low. Clamp the "
            + "flask, put the funnel on it and add filter paper (right-click the funnel, then Add "
            + "filter paper).",
        List.of("ice_bath", "clamp_stand", "flask", "funnel"), false,
        List.of(new PrecipitateStep(ItemType.TEST_TUBE, 10),
            new CheckStep(steps.size(), "", "", "", List.of(), false,
                Lab3Definition::cylindersCold, Lab3Definition::isBenchAction),
            new CheckStep(steps.size(), "", "", "", List.of(), false,
                Lab3Definition::filtrationReady, Lab3Definition::isSetupAction))));
    // B3: the solid onto the funnel, then the test tube rinsed out onto it twice
    steps.add(new FilterStep(steps.size(), "B3 Collect the solid",
        "Filter the solid onto the funnel and rinse it twice with 1 mL of cold water.",
        "Pour the test tube onto the funnel. Then rinse twice: put 1 mL of cold water from your "
            + "cylinder into the test tube with a pipette, then pour the test tube onto the "
            + "funnel.",
        List.of("pipette"), 2));
    // B4: 2-3 drops (0.10-0.15 mL) of cold ether onto the solid from a new pipette. They run
    // through the funnel into the filtration flask, so that's where they're measured. Cold =
    // the ether cylinder was in the ice bath (B2).
    steps.add(new MultiPartStep(steps.size(), "B4 Ether rinse",
        "Rinse the solid with 2-3 drops of cold ether from a new pipette.",
        "Draw up 0.5 mL of cold ether into a new, dry pipette, then drop 2-3 drops onto the "
            + "solid. Too many? Undo and try again.",
        List.of("pipette"), false,
        List.of(new AddSolventStep(ItemType.FILTRATION_FLASK, Substances.ETHER,
                new Range(0.10, 0.15)),
            new CheckStep(steps.size(), "", "", "", List.of(), false,
                Lab3Definition::cylindersCold, Lab3Definition::isDrawAction))));
    // B5: the solid dries under vacuum for 10 minutes and the empty watch glass is weighed (for
    // B6's % recovery), in any order (the lab manual's time-saving tip)
    steps.add(new MultiPartStep(steps.size(), "B5 Dry the solid",
        "Dry the solid under vacuum for 10 minutes and weigh the empty watch glass.",
        "Turn the vacuum on and wait 10 minutes. Meanwhile, put the empty watch glass on the "
            + "scale without taring it.",
        List.of("vacuum_tap", "watch_glass"), false,
        List.of(new TimerStep(ItemType.BUCHNER_FUNNEL, BuchnerFunnel.DRY_MINUTES),
            new WeighStep(RecordField.WATCH_GLASS, new Range(19.5, 20.5)))));
    // B6: the solid scraped onto the watch glass and weighed with it (for the % recovery). The
    // glass has to weigh more than it did empty in B5, so re-weighing it empty doesn't count.
    steps.add(new MultiPartStep(steps.size(), "B6 Weigh the product",
        "Weigh the solid on the watch glass and describe how it looks in your notebook. The % "
            + "recovery will show here.",
        "Drag the funnel onto the watch glass to scrape the solid off, then re-weigh the glass. "
            + "If it's still on the scale, the reading updates.",
        List.of(), false,
        List.of(new CheckStep(steps.size(), "", "", "", List.of(), false,
                lab -> lab.getRecord().getFinalMassG() > lab.getRecord().getWatchGlassMassG(),
                Lab3Definition::isBenchAction),
            new WeighStep(RecordField.FINAL, new Range(19.5, 21)))));
    // B7: the melting range is measured (START), then the right drug is picked
    steps.add(new CheckStep(steps.size(), "B7 Melting point",
        "Measure the melting range, then pick which drug you think the unknown is.",
        "Put some of the solid in the melting point app, press Start, then pick the drug.",
        List.of("melting_point_app"), false,
        lab -> lab.getRecord().getMeltingRange() != null && lab.getRecord().isGuessCorrect(),
        Lab3Definition::isStartAction));
    // B8 (optional): the dried solid scanned (SCAN), then every peak given its right label
    // (LABEL_PEAK); a wrong label is refused, so only right ones are recorded
    steps.add(new CheckStep(steps.size(), "B8 IR spectrum (optional)",
        "Scan your dried solid and label every peak, or skip this step.",
        "Put some of your solid in the IR spectrometer, press Scan, then label each peak.",
        List.of("ir_spectrometer"), true,
        Lab3Definition::peaksLabelled, Lab3Definition::isScanAction));
    return steps;
  }

  private static LabStep step(List<LabStep> before, String title, String instruction,
      List<String> tray, List<String> needed) {
    return new CheckStep(before.size(), title, instruction, NEED_IT, tray, false,
        hasOnBench(needed), Lab3Definition::isBenchAction);
  }

  // Only spawning and moving are expected here, so OrderRule flags any pour or mix. Replace a
  // step's stub before (or together with) making TransferContents/UseItem call Lab.record,
  // or every action in that step is flagged.

  private static boolean isBenchAction(Action action) {
    return action.getKind() == ActionKind.SPAWN || action.getKind() == ActionKind.MOVE;
  }

  // A2, A3, B1 and B2 Helper
  // taking items out, moving them, and using one (labelling, covering, stirring, adding the
  // paper).
  private static boolean isSetupAction(Action action) {
    return isBenchAction(action) || action.getKind() == ActionKind.USE;
  }

  // A3 Helper
  // taking items out, moving them, labelling or covering a cylinder, and filling it from a bottle.
  private static boolean isFillAction(Action action) {
    return isSetupAction(action) || action.getKind() == ActionKind.ADD;
  }

  // B4 Helper
  // taking items out, moving them, and drawing the cold ether up into the pipette.
  private static boolean isDrawAction(Action action) {
    return isBenchAction(action) || action.getKind() == ActionKind.ADD;
  }

  // A2 Helper
  // the conical tube says the batch letter and the test tube says "aqueous" (any case, spaces).
  private static boolean tubesLabelled(Lab lab) {
    String batch = String.valueOf(lab.getUnknown().getBatch());
    boolean conical = false;
    boolean testTube = false;
    for (LabItem item : lab.getBench().getItems()) {
      if (item.getType() == ItemType.CONICAL_TUBE && ((Vessel) item).labelMatches(batch)) {
        conical = true;
      }
      if (item.getType() == ItemType.TEST_TUBE && ((Vessel) item).labelMatches("aqueous")) {
        testTube = true;
      }
    }
    return conical && testTube;
  }

  // A3 Helper
  // one cylinder is labelled "water" and another "ether".
  private static boolean cylindersLabelled(Lab lab) {
    boolean water = false;
    boolean ether = false;
    for (LabItem item : lab.getBench().getItems()) {
      if (item.getType() == ItemType.GRADUATED_CYLINDER) {
        water = water || ((Vessel) item).labelMatches("water");
        ether = ether || ((Vessel) item).labelMatches("ether");
      }
    }
    return water && ether;
  }

  // A3 Helper
  // the cylinder labelled "ether" is covered (ether evaporates).
  private static boolean etherCovered(Lab lab) {
    for (LabItem item : lab.getBench().getItems()) {
      if (item.getType() == ItemType.GRADUATED_CYLINDER && ((Vessel) item).labelMatches("ether")
          && ((Vessel) item).isCovered()) {
        return true;
      }
    }
    return false;
  }

  // A9 Helper
  // the wash water is in: the conical and test tubes together hold more water than A5 alone
  // can give. It counts both tubes, so it stays true once the water is moved to the test tube.
  private static boolean secondWashAdded(Lab lab) {
    double water = 0;
    for (LabItem item : lab.getBench().getItems()) {
      if (item.getType() == ItemType.CONICAL_TUBE || item.getType() == ItemType.TEST_TUBE) {
        for (Layer layer : ((Vessel) item).getMixture().getLayers()) {
          if (layer.getPhase() == Phase.AQUEOUS) {
            water += layer.getVolume();
          }
        }
      }
    }
    return water >= WASHED_WATER_ML;
  }

  // B2 and B4 Helper
  // both cylinders (water and ether, from A3) have been in the ice bath.
  private static boolean cylindersCold(Lab lab) {
    int cold = 0;
    for (LabItem item : lab.getBench().getItems()) {
      if (item.getType() == ItemType.GRADUATED_CYLINDER && ((Vessel) item).isCold()) {
        cold++;
      }
    }
    return cold >= 2;
  }

  // B2 Helper
  // the flask is clamped with the funnel on it, and the funnel has filter paper.
  private static boolean filtrationReady(Lab lab) {
    for (LabItem item : lab.getBench().getItems()) {
      if (item.getType() == ItemType.FILTRATION_FLASK
          && ((FiltrationFlask) item).isAssembled()) {
        LabItem funnel = lab.getBench().getItem(((FiltrationFlask) item).getFunnelId());
        return funnel != null && funnel.getType() == ItemType.BUCHNER_FUNNEL
            && ((BuchnerFunnel) funnel).hasPaper();
      }
    }
    return false;
  }

  // B7: taking out the melting point app and pressing its Start button. The guess isn't an
  // action, so it isn't listed.
  private static boolean isStartAction(Action action) {
    return isBenchAction(action) || action.getOperation() == Operation.START;
  }

  // B8 Helper
  // taking items out, moving them, scanning and labelling peaks; any other use is out of order.
  private static boolean isScanAction(Action action) {
    return isBenchAction(action) || action.getOperation() == Operation.SCAN
        || action.getOperation() == Operation.LABEL_PEAK;
  }

  // B8 Helper
  // scanned, and every peak has its right label.
  private static boolean peaksLabelled(Lab lab) {
    List<Peak> peaks = lab.getRecord().getPeaks();
    for (Peak peak : peaks) {
      if (!peak.getCorrectLabel().equals(lab.getRecord().getPeakLabel(peak.getWavenumber()))) {
        return false;
      }
    }
    return !peaks.isEmpty();
  }

  /** True once the bench holds at least as many of each template as listed. */
  private static Predicate<Lab> hasOnBench(List<String> needed) {
    Map<String, Integer> counts = new HashMap<>();
    for (String templateId : needed) {
      counts.merge(templateId, 1, Integer::sum);
    }
    return lab -> counts.entrySet().stream()
        .allMatch(entry -> lab.getBench().countOf(entry.getKey()) >= entry.getValue());
  }
}
