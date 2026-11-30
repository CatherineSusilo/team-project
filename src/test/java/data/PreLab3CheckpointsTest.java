package data;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import entity.Checkpoint;
import entity.LabStep;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class PreLab3CheckpointsTest {

  @Test
  void everyCheckpointFollowsARealStepOfTheLab() {
    int stepCount = Lab3Definition.steps().size();
    for (Checkpoint checkpoint : PreLab3Checkpoints.checkpoints()) {
      assertTrue(checkpoint.getStepIndex() >= 0 && checkpoint.getStepIndex() < stepCount,
          checkpoint.getStepTitle() + " points past the end of the lab");
    }
  }

  @Test
  void noTwoCheckpointsShareAStep() {
    Set<Integer> seen = new HashSet<>();
    for (Checkpoint checkpoint : PreLab3Checkpoints.checkpoints()) {
      assertTrue(seen.add(checkpoint.getStepIndex()),
          "two checkpoints follow step " + checkpoint.getStepIndex());
    }
  }

  @Test
  void checkpointsFollowTheStepsTheyAreAbout() {
    List<LabStep> steps = Lab3Definition.steps();
    assertEquals("A4", prefix(steps.get(index("Weigh the sample"))));
    assertEquals("A5", prefix(steps.get(index("Add the solvents"))));
    assertEquals("A6", prefix(steps.get(index("Add the base"))));
    assertEquals("A7", prefix(steps.get(index("Mix"))));
    assertEquals("A8", prefix(steps.get(index("Separate the layers"))));
    assertEquals("B2", prefix(steps.get(index("Precipitate the product"))));
    assertEquals("B3", prefix(steps.get(index("Vacuum filter"))));
    assertEquals("B7", prefix(steps.get(index("Take the melting point"))));
  }

  private static int index(String checkpointTitle) {
    return PreLab3Checkpoints.checkpoints().stream()
        .filter(checkpoint -> checkpoint.getStepTitle().equals(checkpointTitle))
        .findFirst().orElseThrow().getStepIndex();
  }

  private static String prefix(LabStep step) {
    return step.getTitle().substring(0, 2);
  }
}
