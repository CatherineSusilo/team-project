package view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import adapter.viewmodel.ItemState;
import java.util.List;
import org.junit.jupiter.api.Test;

class ItemActionsTest {

  private static List<String> operations(String type) {
    return ItemActions.forItem(new ItemState("x-1", type, "x", 0, 0)).stream()
        .map(ItemActions.Action::getOperation).toList();
  }

  @Test
  void cylindersCanBeLabelledAndCovered() {
    assertEquals(List.of("LABEL", "COVER"), operations("GRADUATED_CYLINDER"));
  }

  @Test
  void eachApparatusOffersItsOwnActions() {
    assertEquals(List.of("LABEL", "STIR"), operations("TEST_TUBE"));
    assertEquals(List.of("TARE"), operations("SCALE"));
    assertEquals(List.of("ADD_PAPER"), operations("BUCHNER_FUNNEL"));
    assertEquals(List.of("VACUUM_ON", "VACUUM_OFF"), operations("VACUUM_TAP"));
    assertTrue(operations("PIPETTE").isEmpty());
  }

  @Test
  void onlyTheStirRodStirs() {
    assertTrue(ItemActions.isStirRod(new ItemState("stir_rod-1", "TOOL", "", 0, 0)));
    assertFalse(ItemActions.isStirRod(new ItemState("spatula-1", "TOOL", "", 0, 0)));
  }

  @Test
  void theMeltingPointAppOffersTheDrugPickerAndTakesSamples() {
    assertEquals(List.of(ItemActions.GUESS), operations("MELTING_POINT_APP"));
    assertTrue(ItemActions.isSample(new ItemState("watch_glass-1", "WATCH_GLASS", "", 0, 0)));
    assertFalse(ItemActions.isSample(new ItemState("scale-1", "SCALE", "", 0, 0)));
  }
}
