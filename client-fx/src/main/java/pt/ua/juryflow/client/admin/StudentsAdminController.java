package pt.ua.juryflow.client.admin;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import javafx.util.StringConverter;
import pt.ua.juryflow.client.admin.model.AdminValidation;
import pt.ua.juryflow.client.admin.model.ImportReport;
import pt.ua.juryflow.client.admin.model.ImportRowResult;
import pt.ua.juryflow.client.admin.model.RegisterStudentRequest;
import pt.ua.juryflow.client.common.model.EditionResponse;
import pt.ua.juryflow.client.common.model.PageResponse;
import pt.ua.juryflow.client.common.model.Role;
import pt.ua.juryflow.client.common.model.UserResponse;
import pt.ua.juryflow.client.common.ui.BaseController;
import pt.ua.juryflow.client.common.ui.Dialogs;
import pt.ua.juryflow.client.common.ui.Formats;
import pt.ua.juryflow.client.common.ui.ScreenKit;
import pt.ua.juryflow.client.common.ui.SearchBox;
import pt.ua.juryflow.client.common.ui.Tables;

/** Students: register, enrol in an edition, and the Excel import with a dry run before the real one. */
public class StudentsAdminController extends BaseController {

    private static final int SIZE = 15;

    @FXML private ComboBox<EditionResponse> editionPicker;
    @FXML private Label editionHint;
    @FXML private TableView<UserResponse> enrolledTable;
    @FXML private TextField importPath;
    @FXML private Button dryRunButton;
    @FXML private Button commitButton;
    @FXML private Label importError;
    @FXML private VBox reportBox;
    @FXML private Label reportSummary;
    @FXML private VBox passwordNotice;
    @FXML private TableView<ImportRowResult> reportTable;
    @FXML private TextField studentNumber;
    @FXML private TextField fullName;
    @FXML private TextField email;
    @FXML private TextField username;
    @FXML private PasswordField password;
    @FXML private Label studentNumberError;
    @FXML private Label fullNameError;
    @FXML private Label emailError;
    @FXML private Label usernameError;
    @FXML private Label passwordError;
    @FXML private TextField enrolledSearch;
    @FXML private TextField search;
    @FXML private TableView<UserResponse> studentsTable;
    @FXML private Button previousButton;
    @FXML private Button nextButton;
    @FXML private Label pageLabel;

    private int page;
    private int totalPages = 1;
    private List<UserResponse> shown = List.of();
    private ImportReport lastReport;
    private Path lastFile;
    private SearchBox searchBox;
    private SearchBox enrolledSearchBox;
    private FormGuard register;
    private List<UserResponse> enrolled = List.of();

    private static final String ENROLLED_EMPTY_TITLE = "Nobody is enrolled yet";
    private static final String ENROLLED_EMPTY_BODY = "Enrol students from the list below, or import a class from Excel.";

    @Override
    public void onShow(Object param) {
        ScreenKit.fit(enrolledTable);
        ScreenKit.fit(studentsTable);
        ScreenKit.fit(reportTable);
        editionPicker.setConverter(new StringConverter<>() {
            @Override
            public String toString(EditionResponse edition) {
                return edition == null ? "" : edition.label() + " - " + edition.courseName();
            }

            @Override
            public EditionResponse fromString(String text) {
                return null;
            }
        });
        editionPicker.valueProperty().addListener((obs, old, now) -> {
            resetReport();
            loadEnrolled();
        });
        enrolledTable.getColumns().setAll(
                Tables.sortableColumn("Number", 120, UserResponse::studentNumber),
                Tables.sortableColumn("Name", 240, UserResponse::fullName),
                Tables.sortableColumn("Username", 160, UserResponse::username),
                Tables.sortableColumn("Email", 240, UserResponse::email),
                button("Remove", "unenrol-", this::unenrol));
        studentsTable.getColumns().setAll(
                Tables.sortableColumn("Number", 110, UserResponse::studentNumber),
                Tables.sortableColumn("Name", 220, UserResponse::fullName),
                Tables.sortableColumn("Username", 150, UserResponse::username),
                Tables.sortableColumn("Email", 220, UserResponse::email),
                Tables.sortableColumn("Status", 80, u -> u.active() ? "Active" : "Inactive"),
                button("Enrol in the edition", "enrol-", this::enrol));
        reportTable.getColumns().setAll(
                Tables.sortableColumn("Row", 60, r -> String.valueOf(r.rowNumber())),
                Tables.sortableColumn("Number", 120, ImportRowResult::studentNumber),
                Tables.sortableColumn("Username", 140, ImportRowResult::username),
                Tables.sortableColumn("Result", 140, r -> switch (r.status()) {
                    case CREATED -> lastReport != null && lastReport.committed() ? "Created" : "Would be created";
                    case SKIPPED_EXISTING -> "Already exists";
                    case ERROR -> "Error";
                }),
                Tables.sortableColumn("Message", 280, r -> Formats.orDash(r.message())),
                passwordColumn());
        ScreenKit.placeholder(enrolledTable, ENROLLED_EMPTY_TITLE, ENROLLED_EMPTY_BODY);
        ScreenKit.placeholder(reportTable, "No report yet", "Run a dry run to see what the import would do.");
        ScreenKit.fill(enrolledTable, List.of());
        if (searchBox == null) {
            searchBox = SearchBox.attach(search, q -> {
                page = 0;
                loadStudents();
            });
            enrolledSearchBox = SearchBox.attach(enrolledSearch, q -> showEnrolled());
            register = new FormGuard(() -> FormGuard.join(studentNumber.getText(), fullName.getText(), email.getText(),
                    username.getText(), password.getText()), this::onRegister, this::clearRegisterForm, this::window);
            register.install(studentNumber, fullName, email, username, password);
        }
        page = 0;
        run(() -> app.services().editions().mine(), editions -> {
            editionPicker.setItems(FXCollections.observableArrayList(editions));
            if (editions.isEmpty()) {
                editionHint.setText("There is no edition yet. Create one under Editions first.");
            } else {
                editionPicker.getSelectionModel().selectFirst();
            }
            loadStudents();
        });
    }

    private TableColumn<UserResponse, String> button(String title, String idPrefix, java.util.function.Consumer<UserResponse> action) {
        TableColumn<UserResponse, String> column = new TableColumn<>("");
        column.setPrefWidth(190);
        column.setSortable(false);
        column.setCellValueFactory(cell -> new SimpleStringProperty(""));
        column.setCellFactory(c -> new TableCell<>() {
            @Override
            protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                UserResponse user = empty || getIndex() < 0 || getIndex() >= getTableView().getItems().size()
                        ? null : getTableView().getItems().get(getIndex());
                if (user == null) {
                    setGraphic(null);
                    return;
                }
                Button b = new Button(title);
                b.setId(idPrefix + user.id());
                b.getStyleClass().add("button-ghost");
                b.setDisable(editionPicker.getValue() == null);
                b.setOnAction(e -> action.accept(user));
                setGraphic(b);
            }
        });
        return column;
    }

    private TableColumn<ImportRowResult, String> passwordColumn() {
        TableColumn<ImportRowResult, String> column = new TableColumn<>("Initial password");
        column.setPrefWidth(240);
        column.setSortable(false);
        column.setCellValueFactory(cell -> new SimpleStringProperty(cell.getValue().initialPassword() == null ? "" : cell.getValue().initialPassword()));
        column.setCellFactory(c -> new TableCell<>() {
            @Override
            protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null || item.isEmpty()) {
                    setGraphic(null);
                    setText(null);
                    return;
                }
                Label value = ScreenKit.label(item, "mono");
                Button copy = new Button("Copy");
                copy.getStyleClass().add("button-ghost");
                copy.setOnAction(e -> copy(item));
                javafx.scene.layout.HBox box = new javafx.scene.layout.HBox(8, value, copy);
                box.setAlignment(javafx.geometry.Pos.CENTER_LEFT);
                setGraphic(box);
            }
        });
        return column;
    }

    private static void copy(String text) {
        ClipboardContent content = new ClipboardContent();
        content.putString(text);
        Clipboard.getSystemClipboard().setContent(content);
    }

    // ---- lists ----

    private void loadEnrolled() {
        EditionResponse edition = editionPicker.getValue();
        if (edition == null) {
            enrolled = List.of();
            ScreenKit.fill(enrolledTable, List.of());
            return;
        }
        load(enrolledTable, () -> app.services().editionAdmin().students(edition.id()), students -> {
            enrolled = students;
            editionHint.setText(students.size() + " students enrolled");
            showEnrolled();
        }, this::loadEnrolled);
    }

    /** The enrolled students that match the search box (all of them when it is empty). */
    private void showEnrolled() {
        String q = enrolledSearchBox.query();
        String needle = q.toLowerCase();
        List<UserResponse> matching = q.isEmpty() ? enrolled : enrolled.stream()
                .filter(u -> Formats.orDash(u.studentNumber()).toLowerCase().contains(needle)
                        || u.fullName().toLowerCase().contains(needle)
                        || u.username().toLowerCase().contains(needle)
                        || u.email().toLowerCase().contains(needle))
                .toList();
        enrolledSearchBox.placeholder(enrolledTable, q, ENROLLED_EMPTY_TITLE, ENROLLED_EMPTY_BODY);
        ScreenKit.fill(enrolledTable, matching);
    }

    private void loadStudents() {
        String q = searchBox.query();
        int wanted = page;
        load(studentsTable, () -> app.services().users().list(Role.STUDENT, null, q.isEmpty() ? null : q, wanted, SIZE), result -> {
            if (searchBox.isCurrent(q)) {
                showStudents(result, q);
            }
        }, this::loadStudents);
    }

    private void showStudents(PageResponse<UserResponse> result, String q) {
        shown = result.items();
        page = result.page();
        totalPages = Math.max(1, result.totalPages());
        searchBox.placeholder(studentsTable, q, "No students yet", "Register the first student above, or import a class from Excel.");
        ScreenKit.fill(studentsTable, shown);
        pageLabel.setText("Page " + (page + 1) + " of " + totalPages + "  ·  " + result.totalElements() + " students");
        previousButton.setDisable(page <= 0);
        nextButton.setDisable(page + 1 >= totalPages);
    }

    @FXML
    private void onSearch() {
        searchBox.searchNow();
    }

    @FXML
    private void onPrevious() {
        if (page > 0 && !isBusy()) {
            page--;
            loadStudents();
        }
    }

    @FXML
    private void onNext() {
        if (page + 1 < totalPages && !isBusy()) {
            page++;
            loadStudents();
        }
    }

    private void enrol(UserResponse student) {
        EditionResponse edition = editionPicker.getValue();
        if (edition == null || isBusy()) {
            return;
        }
        run(() -> app.services().editionAdmin().enrol(edition.id(), List.of(student.id())), result -> {
            showSuccess(result.enrolled().isEmpty() ? student.fullName() + " was already enrolled."
                    : student.fullName() + " is now enrolled in " + edition.label() + ".");
            loadEnrolled();
        });
    }

    private void unenrol(UserResponse student) {
        EditionResponse edition = editionPicker.getValue();
        if (edition == null || isBusy() || !Dialogs.confirm(window(), "Remove " + student.fullName() + "?",
                "They are taken out of " + edition.label() + ". Their account stays.", "Remove")) {
            return;
        }
        run(() -> {
            app.services().editionAdmin().unenrol(edition.id(), student.id());
            return student;
        }, done -> {
            showSuccess(done.fullName() + " was removed from " + edition.label() + ".");
            loadEnrolled();
        });
    }

    // ---- register ----

    @FXML
    private void onRegister() {
        if (isBusy()) {
            return;
        }
        RegisterStudentRequest request = new RegisterStudentRequest(text(username), password.getText() == null ? "" : password.getText(),
                text(fullName), text(email), text(studentNumber));
        Map<String, String> errors = AdminValidation.validateNewStudent(request,
                shown.stream().map(UserResponse::username).toList(), shown.stream().map(UserResponse::studentNumber).toList());
        showErrors(errors);
        if (!errors.isEmpty()) {
            return;
        }
        run(() -> app.services().users().createStudent(request), created -> {
            showSuccess(created.fullName() + " was registered. They choose a new password at the first sign-in.");
            clearRegisterForm();
            register.markClean();
            loadStudents();
        }, error -> {
            showErrors(error.fieldErrors());
            showError(error);
        });
    }

    private void clearRegisterForm() {
        for (TextField field : List.of(studentNumber, fullName, email, username, password)) {
            field.clear();
        }
        showErrors(Map.of());
    }

    private void showErrors(Map<String, String> errors) {
        ScreenKit.fieldError(studentNumberError, errors.get("studentNumber"));
        ScreenKit.fieldError(fullNameError, errors.get("fullName"));
        ScreenKit.fieldError(emailError, errors.get("email"));
        ScreenKit.fieldError(usernameError, errors.get("username"));
        ScreenKit.fieldError(passwordError, errors.get("password"));
    }

    private static String text(TextField field) {
        return field.getText() == null ? "" : field.getText().trim();
    }

    // ---- import ----

    @FXML
    private void onBrowse() {
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Choose the Excel file");
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("Excel workbook (*.xlsx)", "*.xlsx"));
        java.io.File file = chooser.showOpenDialog(window());
        if (file != null) {
            importPath.setText(file.getAbsolutePath());
            resetReport();
        }
    }

    private Path chosenFile() {
        String raw = importPath.getText() == null ? "" : importPath.getText().trim();
        if (raw.isEmpty()) {
            ScreenKit.fieldError(importError, "Choose the .xlsx file first.");
            return null;
        }
        Path file = Path.of(raw);
        if (!raw.toLowerCase().endsWith(".xlsx")) {
            ScreenKit.fieldError(importError, "Only .xlsx files can be imported.");
            return null;
        }
        if (!Files.isReadable(file)) {
            ScreenKit.fieldError(importError, "That file cannot be read. Check the path.");
            return null;
        }
        ScreenKit.fieldError(importError, "");
        return file;
    }

    private void resetReport() {
        lastReport = null;
        lastFile = null;
        commitButton.setDisable(true);
        ScreenKit.setShown(reportBox, false);
    }

    @FXML
    private void onDryRun() {
        EditionResponse edition = editionPicker.getValue();
        Path file = chosenFile();
        if (isBusy() || file == null) {
            return;
        }
        if (edition == null) {
            ScreenKit.fieldError(importError, "Choose an edition first.");
            return;
        }
        run(() -> app.services().imports().importStudents(edition.id(), file, true), report -> {
            lastFile = file;
            showReport(report);
            commitButton.setDisable(report.errors() > 0 || report.totalRows() == 0);
        });
    }

    @FXML
    private void onCommit() {
        EditionResponse edition = editionPicker.getValue();
        if (isBusy() || edition == null || lastFile == null || lastReport == null || lastReport.errors() > 0) {
            return;
        }
        Path file = lastFile;
        if (!Dialogs.confirm(window(), "Import " + lastReport.totalRows() + " rows?",
                lastReport.created() + " accounts will be created in " + edition.label() + ". This writes to the server.", "Import now")) {
            return;
        }
        run(() -> app.services().imports().importStudents(edition.id(), file, false), report -> {
            showReport(report);
            commitButton.setDisable(true);
            if (report.committed()) {
                showSuccess("Imported " + report.created() + " new students into " + edition.label() + ". Copy the initial passwords now.");
                loadEnrolled();
                loadStudents();
            } else {
                showError("Nothing was imported: " + report.errors() + " rows have errors.");
            }
        });
    }

    private void showReport(ImportReport report) {
        lastReport = report;
        ScreenKit.setShown(reportBox, true);
        String head = report.committed() ? "Imported" : report.dryRun() ? "Dry run" : "Import refused";
        reportSummary.setText(head + ": " + report.totalRows() + " rows, " + report.created() + (report.committed() ? " created, " : " to create, ")
                + report.skippedExisting() + " already existing, " + report.errors() + " with errors"
                + (report.dryRun() && report.errors() == 0 ? ". Nothing was written; you can import now." : "."));
        boolean passwords = report.committed() && report.rows().stream().anyMatch(r -> r.initialPassword() != null);
        ScreenKit.setShown(passwordNotice, passwords);
        ScreenKit.fill(reportTable, report.rows(), 8);
        reportTable.refresh();
    }

    @FXML
    private void onCopyAll() {
        if (lastReport == null) {
            return;
        }
        copy(lastReport.rows().stream().filter(r -> r.initialPassword() != null)
                .map(r -> r.username() + "\t" + r.initialPassword()).collect(Collectors.joining("\n")));
        showSuccess("Usernames and passwords copied to the clipboard.");
    }
}
