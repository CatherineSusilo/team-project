# CHM136 Virtual Lab

## Team Information

### Team Members
- Catherine Susilo
- Daeun Lee
- Lily You
- Noon Ibrahim

---

## Project Description

### Domain

Chemistry education. A Java Swing app where CHM136 students prepare for their labs by walking
through them virtually first. Students see their pre-lab modules on a dashboard, answer the
pre-procedure questions, then work through a step-by-step simulation of the lab: setting up
the bench, measuring and combining chemicals, and answering checkpoint questions, with feedback
on every step. They can take notes with chemical equations, look up compounds, and export
their notebook and a completion record as PDFs.

The pilot module is **Pre-lab 3: Extraction Lab**: students act as QA at "Lash Miller Inc."
and purify a mislabeled API batch (aspirin or Ponstel contaminated with vanillin) using
liquid-liquid extraction, then weigh the product, take its melting point and identify it.

---

## User Stories

### User Story 1
**Dashboard (modules & export):** As a student, I want a dashboard that shows my pre-lab
modules and my progress on each, lets me open a module, and lets me export a completed module
as a PDF for submission, so I can see what's left and hand in my work.

### User Story 2
**Data storage (JSON & PubChem API):** As a student, I want my progress saved to a JSON file
and chemical data loaded from the PubChem API, so I can pick up where I left off and work with
accurate information about each compound.

### User Story 3
**Procedure scene progression (bench setup, previous & next scenes):** As a student, I want to
move through the procedure one scene at a time with detailed steps, and set up my bench with
the right equipment for each step, so I follow the lab in the correct order.

### User Story 4
**Procedure equipment functionality (combination logic):** As a student, I want to use the lab
equipment and combine items, like adding solvents and reagents or transferring layers between
containers, and see realistic results, so I can practice the techniques before the real lab.

### User Story 5
**Lab comprehension (pacing, mid-procedure quizzing, note taking):** As a student, I want
feedback on each step, questions to answer during the procedure, and notes I can take and
export, so I can fix my mistakes and understand the chemistry.

---

## Use Cases

Each use case follows the same flow: a Swing view calls a **Controller**, which calls the
**Interactor** through its input boundary; the interactor works with the **entities** through a
data access interface and hands the result to a **Presenter**, which updates a **view model**
that the view redraws from.

### Dashboard, quiz and notes
- **LoadDashboard**: show each module with its due date and progress (quiz, Part A, Part B).
- **CheckQuiz**: grade one pre-procedure question and show its feedback.
- **SubmitQuiz**: submit the quiz once every answer is right, and save it.
- **SaveQuiz**: save the answers so far when the student leaves the quiz.
- **ResetModule**: clear a module's progress, keeping the student's unknown sample.
- **SaveNotebook**: save the student's lab notebook (rich text with equations).
- **ExportCompletion**: export a completed module as a one-page PDF completion record, with
  the student number and UTORid typed in at export time (never saved).
- **ExportNotebook**: export a lab notebook as a PDF.
- **SearchCompound**: look up a compound's properties on PubChem.

### Lab simulation
- **NavigateStep**: go to the next step (locked until the current one is complete) or back.
- **SpawnItem**: take a piece of equipment from the tray onto the bench.
- **MoveItem**: move an item on the bench.
- **TransferContents**: pour, pipette or scrape from one container into another.
- **UseItem**: use an item: label, cover, mix, tare, scan, and so on.
- **Wait**: let time pass (settling, cooling, drying).
- **Undo**: undo the last action.
- **GuessUnknown**: identify the unknown drug from its melting point.
- **ShowCheckpoint** / **AnswerCheckpoint**: ask a question between steps and check the answer.

---

## Minimal Viable Product (MVP)

The course asks for one user story and one use case per member. Working with a client
(Prof. Kylie Luska from CHM136) grew the scope, so each member owns several use cases:

| Team Member | MVP Use Case |
|-------------|--------------|
| Catherine Susilo | LoadDashboard, CheckQuiz, SubmitQuiz, SaveQuiz, ResetModule, SaveNotebook, ExportCompletion, ExportNotebook, SearchCompound |
| Noon Ibrahim | NavigateStep, SpawnItem, MoveItem |
| Lily You | TransferContents, UseItem, Wait, GuessUnknown |
| Daeun Lee | Undo, ShowCheckpoint, AnswerCheckpoint, mistake feedback (`MistakeRule`s) |

---

## Entities

### Lab and steps
`Lab` is the aggregate root: the steps, the bench, the student's unknown sample, the results
so far (`LabRecord`) and which steps are complete. Each `LabStep` (e.g. `WeighStep`,
`MixStep`, `FilterStep`, `MultiPartStep`) decides from the lab's state whether it is complete,
and `MistakeRule`s (e.g. `WrongTargetRule`, `AmountRule`, `TareRule`) flag mistakes.

### Equipment and chemistry
`LabItem` and its subclasses are the equipment: `Vessel`, `PasteurPipette`, `StockBottle`,
`Scale`, `IceBath`, `BuchnerFunnel`, `IrSpectrometer` and more, made by `ItemFactory`. A
`Mixture` holds `Layer`s of `Substance`s; `ChemistryEngine` applies reactions like
`AcidBaseRule`, and `RecoveryCalculator` and `MeltingPointApp` produce the results.

### Modules, quizzes and compounds
`LabModule` is a pre-lab module: its overview, `QuizQuestion`s, saved answers, notebook and
progress. `Checkpoint` is a question asked between steps. `Compound` holds the properties
looked up on PubChem.

---

## API Usage

**API Name:** PubChem PUG REST

**Documentation:** [https://pubchem.ncbi.nlm.nih.gov/docs/pug-rest](https://pubchem.ncbi.nlm.nih.gov/docs/pug-rest)

**How it is used in the program:** The **Compound Lookup** link in the header opens a search
box. The SearchCompound use case asks `PubChemCompoundDataAccessObject` for the compound, which
calls PubChem over HTTP (`java.net.http`) and reads the JSON with Gson: name, formula,
structure image, molecular weight, boiling and melting points, and safety data. The call runs
in a `SwingWorker` so the window stays responsive, and the tests use a fake server, never the
real API.

---

## Design Diagrams

### UML Class Diagram

![UML class diagram](docs/uml-class-diagram.png)

### Sequence Diagrams

**A lab action** (TransferContents, UseItem, Wait and the others work the same way):

```mermaid
sequenceDiagram
    actor Student
    participant View as LabView
    participant C as Controller
    participant I as Interactor
    participant D as Lab data access
    participant P as Presenter
    participant VM as LabViewModel
    Student->>View: drag or click an item
    View->>C: execute(...)
    C->>I: execute(input data)
    I->>D: getLab()
    alt physically impossible
        I->>P: prepareFailView(message)
    else allowed
        I->>D: pushSnapshot() (undo point)
        I->>I: change the entities, then lab.record(action)
        I->>P: prepareSuccessView(LabStateData)
        I->>D: saveLab(lab) (a failed save adds a warning)
    end
    P->>VM: setState(...), firePropertyChanged()
    VM-->>View: property change
    View->>Student: redraw the bench, step and feedback
```

**Moving to the next step** (NavigateStep, with a checkpoint question):

```mermaid
sequenceDiagram
    actor Student
    participant View as LabView
    participant CP as CheckpointView
    participant C as NavigateStepController
    participant I as NavigateStepInteractor
    participant D as Lab data access
    participant VM as LabViewModel
    Student->>View: Next
    View->>CP: open(step, onContinue)
    Student->>CP: answer correctly, Continue
    CP-->>View: onContinue()
    View->>C: execute(true)
    C->>I: execute(input data)
    I->>D: getLab()
    I->>I: advance() (only if the step is complete)
    I->>D: saveLab(lab)
    I-->>VM: via presenter: the next step's state
    VM-->>View: property change
    View->>Student: show the next step
```

**Exporting a completion record** (ExportCompletion):

```mermaid
sequenceDiagram
    actor Student
    participant View as DashboardView
    participant C as ExportCompletionController
    participant I as ExportCompletionInteractor
    participant D as Module and lab data access
    participant W as PDF writer
    participant VM as DashboardViewModel
    Student->>View: Export, student number, UTORid, file
    View->>C: execute(title, number, utorid, path)
    C->>I: execute(input data)
    I->>I: check the student number and UTORid
    I->>D: getModule(title), getLab()
    I->>I: check the module is complete
    I->>W: write(report, path)
    I-->>VM: via presenter: "" or the error
    View->>Student: "PDF exported" or a warning
```

---

## How to Run

Requires Java 17 and Maven.

```bash
mvn compile exec:java -Dexec.mainClass=app.LabApp   # launch the app
mvn test                                            # run the tests
mvn checkstyle:check                                # Google style check
```

Or open the project in IntelliJ and run `app.LabApp`.

---

## Notes

- **Saving:** progress (quiz answers, notebook, and the lab with its undo history) is saved to
  `~/.chm136-virtual-lab/save.json` after every action, so closing the app and reopening it
  resumes where the student left off.
- **Architecture:** the code follows Clean Architecture. Dependencies point inward
  (`view`/`data`/`app` → `adapter` → `usecase` → `entity`), only `view` and `app` use Swing, and
  `app.LabApp` only wires the pieces together.
- **CI:** the tests and checkstyle run on every pull request (`.github/workflows`).
- **Client:** the lab content and feedback were developed with Prof. Kylie Luska from the
  Department of Chemistry, using the CHM136 lab manual.
