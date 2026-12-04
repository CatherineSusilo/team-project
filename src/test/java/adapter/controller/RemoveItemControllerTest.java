package adapter.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;
import usecase.removeitem.RemoveItemInputBoundary;

class RemoveItemControllerTest {

  @Test
  void passesTheItemToPutAway() {
    String[] asked = {null};
    RemoveItemInputBoundary interactor = in -> asked[0] = in.getItemId();

    new RemoveItemController(interactor).execute("pipette-2");

    assertEquals("pipette-2", asked[0]);
  }
}
