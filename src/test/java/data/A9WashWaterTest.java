package data;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import entity.Action;
import entity.ActionKind;
import entity.ApiType;
import entity.ItemFactory;
import entity.ItemTemplates;
import entity.Lab;
import entity.StepStatus;
import entity.UnknownSample;
import entity.Vec2;
import entity.Vessel;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * A9 with the real Lab 3 rules: wash water from the wrong place gets WashWaterRule's hint, not
 * OrderRule's general one, and topping up the water cylinder is still fine.
 */
class A9WashWaterTest {
  private static final int A9 = 8;

  private final InMemoryLabDataAccessObject dataAccess = new InMemoryLabDataAccessObject(
      List.of(PreLab3Quiz.module()), () -> new UnknownSample('A', ApiType.ASPIRIN));
  private final Lab lab = atA9();

  /** A Lab 3 lab on A9 (A1-A8 done). */
  private Lab atA9() {
    String json = dataAccess.labJson.toJson(dataAccess.getLab())
        .replace("\"currentIndex\":0", "\"currentIndex\":" + A9)
        .replace("\"completedSteps\":[]", "\"completedSteps\":[0,1,2,3,4,5,6,7]");
    Lab restored = dataAccess.readLab(json);
    for (String template : List.of("water_bottle", "cylinder", "conical_tube", "test_tube",
        "pipette")) {
      restored.getBench().addItem(new ItemFactory().create(
          ItemTemplates.find(template).orElseThrow(), restored.getBench().nextId(template)),
          new Vec2(50, 50));
    }
    return restored;
  }

  @Test
  void startsOnA9() {
    assertEquals(A9, lab.getCurrentIndex());
  }

  @Test
  void theWaterBottleIntoTheConicalTubeGetsTheWashWaterHint() {
    lab.record(new Action(ActionKind.ADD, "water_bottle-1", "conical_tube-1", 2, null, ""));

    assertEquals("Use the water in your water cylinder, drawn up with your water pipette.",
        lab.message());
  }

  @Test
  void drawingFromTheAqueousTestTubeGetsTheWashWaterHint() {
    ((Vessel) lab.getBench().getItem("test_tube-1")).setLabel("aqueous");   // as in A2
    lab.record(new Action(ActionKind.MOVE_LIQUID, "test_tube-1", "pipette-1", 2, null, ""));

    assertEquals("That's your aqueous layer, with your drug in it. Leave it in the test tube "
        + "and use the water in your water cylinder.", lab.message());
  }

  @Test
  void toppingUpTheWaterCylinderIsNotAMistake() {
    assertNotEquals(StepStatus.MISTAKE,
        lab.record(new Action(ActionKind.ADD, "water_bottle-1", "cylinder-1", 2, null, "")));
  }
}
