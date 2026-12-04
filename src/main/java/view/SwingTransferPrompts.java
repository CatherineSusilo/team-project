package view;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dialog;
import java.awt.FlowLayout;
import java.awt.Font;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.OptionalDouble;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import javax.swing.BorderFactory;
import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JFormattedTextField;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JRadioButton;
import javax.swing.JSpinner;
import javax.swing.SpinnerNumberModel;

/** The real prompts: small dialogs over the lab window. */
final class SwingTransferPrompts implements TransferPrompts {

  private static final double ML_STEP = 0.5;
  private static final double GRAM_STEP = 0.001;
  private static final double PUMP_STEP = 1;

  private final Supplier<Component> owner;

  /**
   * Creates the prompts.
   *
   * @param owner the window the dialogs open over, looked up each time (it can change)
   */
  SwingTransferPrompts(Supplier<Component> owner) {
    this.owner = owner;
  }

  @Override
  public OptionalDouble amount(String title, String unit, double initial, double max) {
    boolean grams = "g".equals(unit);
    JSpinner spinner = spinner(initial, max, grams ? GRAM_STEP : ML_STEP, grams);
    if (!askAmount(title, spinner, unit)) {
      return OptionalDouble.empty();
    }
    return checked(spinner, overTheMost(typedValue(spinner), max, unit));
  }

  @Override
  public OptionalDouble draw(String title, double initial, double holds, double available) {
    double most = Math.max(0, Math.min(available, TransferRouter.PIPETTE_ML - holds));
    JSpinner spinner = spinner(initial, most, ML_STEP, false);
    if (!askAmount(title, spinner, "mL")) {
      return OptionalDouble.empty();
    }
    return checked(spinner, pipetteTooMuch(Mode.DRAW, typedValue(spinner), holds, available));
  }

  // Shows the spinner and its unit; true if the student pressed OK.
  private boolean askAmount(String title, JSpinner spinner, String unit) {
    JPanel panel = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
    panel.add(new JLabel("Amount:"));
    panel.add(spinner);
    panel.add(new JLabel(unit));
    return JOptionPane.showConfirmDialog(owner.get(), panel, title,
        JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) == JOptionPane.OK_OPTION;
  }

  // The amount to use, or nothing (after saying why) when it's too much.
  private OptionalDouble checked(JSpinner spinner, String tooMuch) {
    if (tooMuch != null) {
      tooMuch(tooMuch);                    // nothing happens, so the student can try again
      return OptionalDouble.empty();
    }
    return OptionalDouble.of(chosen(spinner));
  }

  @Override
  public PipetteChoice pipette(String title, boolean canDispense, boolean canDraw,
      boolean canPump, double holds, double available, int pumps, double drawStart) {
    Map<Mode, JRadioButton> buttons = new EnumMap<>(Mode.class);
    ButtonGroup group = new ButtonGroup();
    JPanel modes = new JPanel(new java.awt.GridLayout(0, 1));
    addMode(modes, group, buttons, Mode.DISPENSE, canDispense, "Empty the pipette into it");
    addMode(modes, group, buttons, Mode.DRAW, canDraw, "Draw liquid up");
    addMode(modes, group, buttons, Mode.PUMP, canPump, "Pump to mix");
    for (Mode mode : Mode.values()) {
      if (buttons.get(mode).isEnabled()) {
        buttons.get(mode).setSelected(true);
        break;
      }
    }

    JSpinner spinner = spinner(0, TransferRouter.PIPETTE_ML, ML_STEP, false);
    JLabel unit = new JLabel("mL");
    Runnable refill = () -> {
      Mode mode = selected(buttons);
      SpinnerNumberModel model = (SpinnerNumberModel) spinner.getModel();
      if (mode == Mode.PUMP) {
        model.setMaximum((double) 200);
        model.setStepSize(PUMP_STEP);
        model.setValue((double) pumps);
        useEditor(spinner, "0");
        unit.setText("pumps");
      } else {
        double most = mode == Mode.DISPENSE ? holds
            : Math.min(available, TransferRouter.PIPETTE_ML - holds);
        model.setMaximum(most);
        model.setStepSize(ML_STEP);
        model.setValue(mode == Mode.DRAW ? Math.min(most, drawStart) : most);
        useEditor(spinner, "0.0#");
        unit.setText("mL");
      }
    };
    for (JRadioButton button : buttons.values()) {
      button.addActionListener(event -> refill.run());
    }
    refill.run();

    JPanel row = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
    row.add(new JLabel("Amount:"));
    row.add(spinner);
    row.add(unit);
    JPanel panel = new JPanel(new BorderLayout(0, 6));
    panel.add(modes, BorderLayout.CENTER);
    panel.add(row, BorderLayout.SOUTH);
    int answer = JOptionPane.showConfirmDialog(owner.get(), panel, title,
        JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
    if (answer != JOptionPane.OK_OPTION) {
      return null;
    }
    String tooMuch = pipetteTooMuch(selected(buttons), typedValue(spinner), holds, available);
    if (tooMuch != null) {
      tooMuch(tooMuch);                    // nothing happens, so the student can try again
      return null;
    }
    return new PipetteChoice(selected(buttons), chosen(spinner));
  }

  /**
   * Why a pipette amount can't be done, or null if it can. The spinner would quietly use its
   * most instead, so the student is told rather than surprised.
   *
   * @param mode what the student picked
   * @param typed what they typed, in mL (pumps are never too many)
   * @param holds what the pipette holds now, in mL
   * @param available what the container holds, in mL
   * @return what to tell the student, or null if it's fine
   */
  static String pipetteTooMuch(Mode mode, double typed, double holds, double available) {
    if (mode == Mode.DRAW && isOver(typed, TransferRouter.PIPETTE_ML - holds, "mL")) {
      String already = holds > 0 ? " It already has " + shown(holds, "mL") + " mL in it." : "";
      return "A pipette only holds " + shown(TransferRouter.PIPETTE_ML, "mL") + " mL." + already;
    }
    if (mode == Mode.DRAW && isOver(typed, available, "mL")) {
      return "There's only " + shown(available, "mL") + " mL to draw up.";
    }
    if (mode == Mode.DISPENSE && isOver(typed, holds, "mL")) {
      return "The pipette only has " + shown(holds, "mL") + " mL in it.";
    }
    return null;
  }

  /**
   * Why an amount is too much, or null if it isn't.
   *
   * @param typed what the student typed
   * @param max the most allowed
   * @param unit "mL" or "g"
   * @return what to tell the student, or null if it's fine
   */
  static String overTheMost(double typed, double max, String unit) {
    if (!isOver(typed, max, unit)) {
      return null;
    }
    return "That's too much: the most here is " + shown(max, unit) + " " + unit + ".";
  }

  // Over the limit by more than the spinner can show: it rounds to 0.01 mL (0.001 g), so a
  // limit of 0.237 mL shows as "0.24", and pressing OK on that mustn't count as too much.
  private static boolean isOver(double typed, double limit, String unit) {
    return typed > limit + ("g".equals(unit) ? 0.0005 : 0.005);
  }

  // An amount the way the spinner shows it: "2.0", "0.24", or "0.150" for grams.
  static String shown(double amount, String unit) {
    return new DecimalFormat("g".equals(unit) ? "0.000" : "0.0#",
        DecimalFormatSymbols.getInstance(Locale.ROOT)).format(amount);
  }

  private void tooMuch(String message) {
    JOptionPane.showMessageDialog(owner.get(), message, "Too much",
        JOptionPane.WARNING_MESSAGE);
  }

  // What the student typed, even if it's over the spinner's most (which would otherwise be
  // thrown away). Untouched text is the spinner's own value, not its rounded display.
  static double typedValue(JSpinner spinner) {
    double value = ((Number) spinner.getValue()).doubleValue();
    if (spinner.getEditor() instanceof JSpinner.NumberEditor) {
      JSpinner.NumberEditor editor = (JSpinner.NumberEditor) spinner.getEditor();
      String text = editor.getTextField().getText().trim();
      if (text.equals(editor.getFormat().format(value))) {
        return value;
      }
      try {
        return editor.getFormat().parse(text).doubleValue();
      } catch (java.text.ParseException e) {
        // fall through to the spinner's value
      }
    }
    return value;
  }

  // The amount to use once it's known not to be too much: what was typed, kept within the
  // spinner's range (a value a hair over the most, within its rounding, becomes the most).
  private static double chosen(JSpinner spinner) {
    SpinnerNumberModel model = (SpinnerNumberModel) spinner.getModel();
    double most = ((Number) model.getMaximum()).doubleValue();
    double least = ((Number) model.getMinimum()).doubleValue();
    return Math.max(least, Math.min(most, typedValue(spinner)));
  }

  @Override
  public void drops(String title, String what, int goal, int alreadyIn, BooleanSupplier addDrop,
      BooleanSupplier removeDrop) {
    int[] added = {0};
    // the total in the container, so 15 drops, Done, then 8 more reads "23 / 20"
    JLabel counter = new JLabel(counterText(alreadyIn, goal), JLabel.CENTER);
    counter.setFont(counter.getFont().deriveFont(Font.BOLD, 28f));
    JButton add = new JButton("+ Add a drop of " + what);
    // Undo can't be pressed while this prompt is open, so an extra drop is taken back here.
    JButton remove = new JButton("- Take one back");
    remove.setEnabled(false);
    add.addActionListener(event -> {
      if (addDrop.getAsBoolean()) {
        added[0]++;
        counter.setText(counterText(alreadyIn + added[0], goal));
        remove.setEnabled(true);
      }
    });
    remove.addActionListener(event -> {
      // only drops from this prompt: earlier ones belong to other actions on the undo list
      if (added[0] > 0 && removeDrop.getAsBoolean()) {
        added[0]--;
        counter.setText(counterText(alreadyIn + added[0], goal));
        remove.setEnabled(added[0] > 0);
      }
    });
    Component parent = owner.get();
    JDialog dialog = new JDialog(
        parent == null ? null : javax.swing.SwingUtilities.getWindowAncestor(parent), title,
        Dialog.ModalityType.APPLICATION_MODAL);
    JButton done = new JButton("Done");
    done.addActionListener(event -> dialog.dispose());
    JPanel buttons = new JPanel(new FlowLayout(FlowLayout.CENTER, 12, 0));
    buttons.add(remove);
    buttons.add(add);
    buttons.add(done);
    JPanel content = new JPanel(new BorderLayout(0, 12));
    content.setBorder(BorderFactory.createEmptyBorder(16, 24, 16, 24));
    content.add(counter, BorderLayout.CENTER);
    content.add(buttons, BorderLayout.SOUTH);
    dialog.setContentPane(content);
    dialog.pack();
    dialog.setLocationRelativeTo(parent);
    dialog.setVisible(true);
  }

  @Override
  public String text(String title, String message) {
    return JOptionPane.showInputDialog(owner.get(), message, title, JOptionPane.PLAIN_MESSAGE);
  }

  @Override
  public String choice(String title, String message, List<String> options) {
    Object picked = JOptionPane.showInputDialog(owner.get(), message, title,
        JOptionPane.PLAIN_MESSAGE, null, options.toArray(), options.get(0));
    return picked == null ? null : picked.toString();
  }

  @Override
  public void notice(String message) {
    JOptionPane.showMessageDialog(owner.get(), message, "Pipette",
        JOptionPane.INFORMATION_MESSAGE);
  }

  /** "7 / 10", or just "7" when the step names no number. */
  static String counterText(int added, int goal) {
    return goal > 0 ? added + " / " + goal : String.valueOf(added);
  }

  private static void addMode(JPanel panel, ButtonGroup group, Map<Mode, JRadioButton> buttons,
      Mode mode, boolean enabled, String text) {
    JRadioButton button = new JRadioButton(text);
    button.setEnabled(enabled);
    group.add(button);
    panel.add(button);
    buttons.put(mode, button);
  }

  private static Mode selected(Map<Mode, JRadioButton> buttons) {
    for (Map.Entry<Mode, JRadioButton> entry : buttons.entrySet()) {
      if (entry.getValue().isSelected()) {
        return entry.getKey();
      }
    }
    return Mode.DISPENSE;
  }

  static JSpinner spinner(double initial, double max, double step, boolean grams) {
    JSpinner spinner = new JSpinner(new SpinnerNumberModel(Math.min(initial, max), 0.0, max,
        step));
    useEditor(spinner, grams ? "0.000" : "0.0#");
    return spinner;
  }

  // Swing's default, when the field loses focus (as it does when OK is clicked), is to throw
  // away text over the most and put the old value back, so "5" would quietly become "2.0".
  // Keeping the text lets typedValue see what was typed and say it's too much.
  private static void useEditor(JSpinner spinner, String pattern) {
    JSpinner.NumberEditor editor = new JSpinner.NumberEditor(spinner, pattern);
    editor.getTextField().setFocusLostBehavior(JFormattedTextField.PERSIST);
    spinner.setEditor(editor);
  }
}
