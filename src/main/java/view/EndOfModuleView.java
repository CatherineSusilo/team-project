package view;

import java.awt.Color;
import java.awt.Component;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;

/**
 * The last screen of the module, shown after B8 or after Skip IR: what the unknown turned out to
 * be and whether the student's guess was right, with a button back to the dashboard.
 *
 * <p>Everything is already saved by then, so the panel only shows the result; what the button does
 * is passed in by whoever creates it.
 */
class EndOfModuleView extends JPanel {

  private final JLabel batch = new JLabel();
  private final JLabel api = new JLabel();
  private final JLabel guess = new JLabel();

  /**
   * Builds the screen.
   *
   * @param onBackToDashboard called when the student clicks Back to dashboard
   */
  EndOfModuleView(Runnable onBackToDashboard) {
    setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
    setBackground(Color.WHITE);
    setBorder(BorderFactory.createEmptyBorder(64, 48, 24, 48));

    centered(Theme.circle("✓", 72, 36f));
    add(Box.createVerticalStrut(16));
    JLabel title = new JLabel("Module Complete!");
    title.setFont(Theme.bold(Theme.HEADER_SIZE));
    centered(title);
    add(Box.createVerticalStrut(16));
    centered(batch);
    add(Box.createVerticalStrut(6));
    centered(api);
    add(Box.createVerticalStrut(6));
    centered(guess);
    add(Box.createVerticalStrut(24));
    JButton back = Theme.filledButton("Back to dashboard", Theme.GREEN, Theme.ON_GREEN);
    back.addActionListener(event -> onBackToDashboard.run());
    centered(back);
  }

  /**
   * Shows the result.
   *
   * @param batchLetter the unknown's batch, e.g. 'A', or ' ' if there was none
   * @param apiName what the unknown was, or "" if there was none
   * @param guessCorrect whether the student's melting point guess was right
   */
  void show(char batchLetter, String apiName, boolean guessCorrect) {
    batch.setText("Your unknown was batch " + batchLetter + ".");
    api.setText(apiName.isEmpty() ? "" : "It was " + apiName + ".");
    guess.setText(guessCorrect ? "Your guess was correct." : "Your guess didn't match.");
  }

  private void centered(JComponent component) {
    component.setAlignmentX(Component.CENTER_ALIGNMENT);
    add(component);
  }
}
