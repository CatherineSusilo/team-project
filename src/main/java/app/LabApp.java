package app;

import adapter.controller.AnswerCheckpointController;
import adapter.controller.CheckQuizController;
import adapter.controller.ExportCompletionController;
import adapter.controller.ExportNotebookController;
import adapter.controller.GuessUnknownController;
import adapter.controller.LoadDashboardController;
import adapter.controller.MoveItemController;
import adapter.controller.NavigateStepController;
import adapter.controller.RemoveItemController;
import adapter.controller.ResetModuleController;
import adapter.controller.SaveNotebookController;
import adapter.controller.SaveQuizController;
import adapter.controller.SearchCompoundController;
import adapter.controller.ShowCheckpointController;
import adapter.controller.SpawnItemController;
import adapter.controller.SubmitQuizController;
import adapter.controller.TransferContentsController;
import adapter.controller.UndoController;
import adapter.controller.UseItemController;
import adapter.controller.WaitController;
import adapter.presenter.AnswerCheckpointPresenter;
import adapter.presenter.CheckQuizPresenter;
import adapter.presenter.ExportCompletionPresenter;
import adapter.presenter.ExportNotebookPresenter;
import adapter.presenter.GuessUnknownPresenter;
import adapter.presenter.LoadDashboardPresenter;
import adapter.presenter.MoveItemPresenter;
import adapter.presenter.NavigateStepPresenter;
import adapter.presenter.RemoveItemPresenter;
import adapter.presenter.ResetModulePresenter;
import adapter.presenter.SaveNotebookPresenter;
import adapter.presenter.SaveQuizPresenter;
import adapter.presenter.SearchCompoundPresenter;
import adapter.presenter.ShowCheckpointPresenter;
import adapter.presenter.SpawnItemPresenter;
import adapter.presenter.SubmitQuizPresenter;
import adapter.presenter.TransferContentsPresenter;
import adapter.presenter.UndoPresenter;
import adapter.presenter.UseItemPresenter;
import adapter.presenter.WaitPresenter;
import adapter.viewmodel.CheckpointViewModel;
import adapter.viewmodel.CompoundViewModel;
import adapter.viewmodel.DashboardViewModel;
import adapter.viewmodel.LabViewModel;
import adapter.viewmodel.QuizViewModel;
import data.JsonLabDataAccessObject;
import data.Lab3Definition;
import data.PdfCompletionReportWriter;
import data.PdfNotebookWriter;
import data.PubChemCompoundDataAccessObject;
import data.RandomChoiceOrderer;
import entity.AcidBaseRule;
import entity.ChemistryEngine;
import entity.ItemFactory;
import java.awt.Desktop;
import java.awt.GraphicsEnvironment;
import java.awt.desktop.QuitStrategy;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.nio.file.Path;
import java.time.Clock;
import java.util.List;
import java.util.Random;
import javax.swing.JFrame;
import javax.swing.SwingUtilities;
import usecase.LabStateMapper;
import usecase.answercheckpoint.AnswerCheckpointInteractor;
import usecase.checkquiz.CheckQuizInteractor;
import usecase.exportcompletion.ExportCompletionInteractor;
import usecase.exportnotebook.ExportNotebookInteractor;
import usecase.guessunknown.GuessUnknownInteractor;
import usecase.loaddashboard.LoadDashboardInteractor;
import usecase.moveitem.MoveItemInteractor;
import usecase.navigatestep.NavigateStepInteractor;
import usecase.removeitem.RemoveItemInteractor;
import usecase.resetmodule.ResetModuleInteractor;
import usecase.savenotebook.SaveNotebookInteractor;
import usecase.savequiz.SaveQuizInteractor;
import usecase.searchcompound.SearchCompoundInteractor;
import usecase.showcheckpoint.ShowCheckpointInteractor;
import usecase.spawnitem.SpawnItemInteractor;
import usecase.submitquiz.SubmitQuizInteractor;
import usecase.transfercontents.TransferContentsInteractor;
import usecase.undo.UndoInteractor;
import usecase.useitem.UseItemInteractor;
import usecase.wait.WaitInteractor;
import view.CheckpointView;
import view.CompoundSearchView;
import view.DashboardView;
import view.LabView;
import view.QuizView;
import view.Theme;

/**
 * Builds the DAO, interactors, presenters, controllers and views, then opens the dashboard.
 */
public class LabApp {

  /**
   * Wires the app together and opens the dashboard window.
   *
   * @param args unused
   */
  public static void main(String[] args) {
    JsonLabDataAccessObject dataAccess = new JsonLabDataAccessObject(
        Path.of(System.getProperty("user.home"), ".chm136-virtual-lab", "save.json"));

    DashboardViewModel dashboardViewModel = new DashboardViewModel();
    LoadDashboardController loadDashboardController = new LoadDashboardController(
        new LoadDashboardInteractor(dataAccess, dataAccess,
            new LoadDashboardPresenter(dashboardViewModel, Clock.systemDefaultZone()),
            new RandomChoiceOrderer(new Random())));
    SaveNotebookController saveNotebookController = new SaveNotebookController(
        new SaveNotebookInteractor(dataAccess, new SaveNotebookPresenter(dashboardViewModel)));
    ExportCompletionController exportCompletionController = new ExportCompletionController(
        new ExportCompletionInteractor(dataAccess, dataAccess, new PdfCompletionReportWriter(),
            new ExportCompletionPresenter(dashboardViewModel), Clock.systemDefaultZone()));
    ExportNotebookController exportNotebookController = new ExportNotebookController(
        new ExportNotebookInteractor(new PdfNotebookWriter(),
            new ExportNotebookPresenter(dashboardViewModel)));

    QuizViewModel quizViewModel = new QuizViewModel();
    CheckQuizController checkQuizController = new CheckQuizController(
        new CheckQuizInteractor(dataAccess, new CheckQuizPresenter(quizViewModel)));
    SubmitQuizController submitQuizController = new SubmitQuizController(
        new SubmitQuizInteractor(dataAccess, dataAccess, new SubmitQuizPresenter(quizViewModel)));
    SaveQuizController saveQuizController = new SaveQuizController(
        new SaveQuizInteractor(dataAccess, new SaveQuizPresenter(quizViewModel)));

    CompoundViewModel compoundViewModel = new CompoundViewModel();
    SearchCompoundController searchCompoundController = new SearchCompoundController(
        new SearchCompoundInteractor(new PubChemCompoundDataAccessObject(),
            new SearchCompoundPresenter(compoundViewModel)));

    LabViewModel labViewModel = new LabViewModel();
    labViewModel.setState(LabStateMapper.from(dataAccess.getLab()));
    NavigateStepController navigateStepController = new NavigateStepController(
        new NavigateStepInteractor(dataAccess, new NavigateStepPresenter(labViewModel)));
    SpawnItemController spawnItemController = new SpawnItemController(
        new SpawnItemInteractor(dataAccess, new SpawnItemPresenter(labViewModel),
            new ItemFactory()));
    MoveItemController moveItemController = new MoveItemController(
        new MoveItemInteractor(dataAccess, new MoveItemPresenter(labViewModel)));
    TransferContentsController transferContentsController = new TransferContentsController(
        new TransferContentsInteractor(dataAccess, new TransferContentsPresenter(labViewModel),
            new ChemistryEngine(List.of(new AcidBaseRule()))));
    UseItemController useItemController = new UseItemController(
        new UseItemInteractor(dataAccess, new UseItemPresenter(labViewModel)));
    WaitController waitController = new WaitController(
        new WaitInteractor(dataAccess, new WaitPresenter(labViewModel)));
    GuessUnknownController guessUnknownController = new GuessUnknownController(
        new GuessUnknownInteractor(dataAccess, new GuessUnknownPresenter(labViewModel)));
    UndoController undoController = new UndoController(
        new UndoInteractor(dataAccess, new UndoPresenter(labViewModel)));
    RemoveItemController removeItemController = new RemoveItemController(
        new RemoveItemInteractor(dataAccess, new RemoveItemPresenter(labViewModel),
            Lab3Definition::stillNeeded));
    ResetModuleController resetModuleController = new ResetModuleController(
        new ResetModuleInteractor(dataAccess,
            new ResetModulePresenter(labViewModel, dashboardViewModel)));

    CheckpointViewModel checkpointViewModel = new CheckpointViewModel();
    ShowCheckpointController showCheckpointController = new ShowCheckpointController(
        new ShowCheckpointInteractor(dataAccess, new ShowCheckpointPresenter(checkpointViewModel),
            new RandomChoiceOrderer(new Random())));
    AnswerCheckpointController answerCheckpointController = new AnswerCheckpointController(
        new AnswerCheckpointInteractor(dataAccess,
            new AnswerCheckpointPresenter(checkpointViewModel)));

    SwingUtilities.invokeLater(() -> {
      Theme.installDefaultFonts();
      JFrame frame = new JFrame("CHM136 Virtual Lab");
      // Closing goes through the dashboard first, so an open notebook is saved.
      frame.setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);
      if (Desktop.isDesktopSupported()
          && Desktop.getDesktop().isSupported(Desktop.Action.APP_QUIT_STRATEGY)) {
        // Make Cmd+Q on a Mac close the windows (and save) instead of quitting straight away.
        Desktop.getDesktop().setQuitStrategy(QuitStrategy.CLOSE_ALL_WINDOWS);
      }
      QuizView quizView = new QuizView(quizViewModel, checkQuizController,
          submitQuizController, saveQuizController);
      CompoundSearchView compoundSearchView =
          new CompoundSearchView(compoundViewModel, searchCompoundController);
      CheckpointView checkpointView = new CheckpointView(checkpointViewModel,
          showCheckpointController, answerCheckpointController);
      LabView labView = new LabView(labViewModel, navigateStepController, spawnItemController,
          moveItemController, checkpointView);
      labView.setOnUndo(undoController::execute);
      labView.setTransferContents(transferContentsController);
      labView.setUseItem(useItemController);
      labView.setWait(waitController);
      labView.setGuessUnknown(guessUnknownController);
      labView.setRemoveItem(removeItemController);
      DashboardView dashboard = new DashboardView(dashboardViewModel, loadDashboardController,
          saveNotebookController, resetModuleController, exportCompletionController,
          exportNotebookController, quizView, compoundSearchView, page -> {
            frame.setContentPane(page);
            frame.getRootPane().revalidate();
            frame.getRootPane().repaint();
          }, labView);
      frame.setContentPane(dashboard);
      frame.addWindowListener(new WindowAdapter() {
        @Override
        public void windowClosing(WindowEvent event) {
          if (dashboard.saveBeforeClosing()) {
            System.exit(0);
          }
        }
      });
      frame.setBounds(GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds());
      frame.setExtendedState(JFrame.MAXIMIZED_BOTH);
      frame.setVisible(true);
    });
  }
}
