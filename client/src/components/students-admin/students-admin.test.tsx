import { fireEvent, screen, waitFor, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { describe, expect, it } from "vitest";
import { StudentsAdmin } from "./students-admin";
import { studentsAdminContent as c } from "@/data/students-admin/students-admin-content";
import { getServices } from "@/services";
import { renderAs } from "@/test-utils/render";

const marta = { userId: 1, role: "PROFESSOR" as const, admin: true };
const csv = "number,name,email,username\n000101,Student X,student.x@students.example,student.x\n000001,Student Z,student.z@students.example,student.z\n000104,Student W,not-an-email,student.w\n";

async function chooseFile(content: string, name = "students.csv") {
  const input = await screen.findByLabelText(c.fileLabel);
  fireEvent.change(input, { target: { files: [new File([content], name)] } });
}

describe("StudentsAdmin", () => {
  it("lists and searches students", async () => {
    renderAs("marta", <StudentsAdmin />);

    expect(await screen.findByRole("heading", { level: 1, name: c.title })).toBeInTheDocument();
    expect(await screen.findByRole("row", { name: /Ana Silva/ })).toBeInTheDocument();

    await userEvent.type(screen.getByLabelText(c.search), "paulo");

    await waitFor(() => expect(screen.queryByRole("row", { name: /Ana Silva/ })).not.toBeInTheDocument());
    expect(screen.getByRole("row", { name: /Paulo Reis/ })).toBeInTheDocument();
  });

  it("validates the registration form", async () => {
    renderAs("marta", <StudentsAdmin />);
    await screen.findByRole("heading", { name: c.registerCard });

    await userEvent.click(screen.getByRole("button", { name: c.register }));

    expect(await screen.findByText("Use 5 to 9 digits")).toBeInTheDocument();
    expect(screen.getByText("Enter a valid email address")).toBeInTheDocument();
    expect(screen.getByText("At least 8 characters")).toBeInTheDocument();
  });

  it("registers a student", async () => {
    renderAs("marta", <StudentsAdmin />);
    await screen.findByRole("heading", { name: c.registerCard });

    await userEvent.type(screen.getByLabelText(new RegExp(c.fields.studentNumber)), "000301");
    await userEvent.type(screen.getByLabelText(new RegExp(c.fields.fullName)), "Student New");
    await userEvent.type(screen.getByLabelText(new RegExp(`^${c.fields.email}`)), "new@students.example");
    await userEvent.type(screen.getByLabelText(new RegExp(c.fields.username)), "student.new");
    await userEvent.type(screen.getByLabelText(new RegExp(c.fields.password)), "long-enough-1");
    await userEvent.click(screen.getByRole("button", { name: c.register }));

    expect(await screen.findByText(c.registered("Student New"))).toBeInTheDocument();
    expect((await getServices().students.listStudents("000301")).length).toBe(1);
  });

  it("shows a preview with row-by-row errors for an uploaded csv", async () => {
    renderAs("marta", <StudentsAdmin />);

    await chooseFile(csv);

    const preview = within((await screen.findByText(new RegExp(c.previewCard))).closest("div")!);
    expect(await preview.findByRole("row", { name: /Student X/ })).toHaveTextContent(c.ok);
    expect(preview.getByRole("row", { name: /Student Z/ })).toHaveTextContent("Number already registered");
    expect(preview.getByRole("row", { name: /Student W/ })).toHaveTextContent("Invalid email");
    expect(screen.getByText(c.summary(3, 1, 2))).toBeInTheDocument();
  });

  it("imports only the valid rows", async () => {
    renderAs("marta", <StudentsAdmin />);
    await chooseFile(csv);

    await userEvent.click(await screen.findByRole("button", { name: c.importValid }));

    expect(await screen.findByText(c.imported(1, 2))).toBeInTheDocument();
    expect((await getServices().students.listStudents("student.x")).length).toBe(1);
    expect(marta.admin).toBe(true);
  });

  it("explains an unsupported file", async () => {
    renderAs("marta", <StudentsAdmin />);

    await chooseFile("hello", "notes.txt");

    expect(await screen.findByText(/Use an .xlsx or .csv file/)).toBeInTheDocument();
  });

  it("explains a file with missing columns", async () => {
    renderAs("marta", <StudentsAdmin />);

    await chooseFile("name,email\nA,b@c.de\n");

    expect(await screen.findByText(/Missing columns: number/)).toBeInTheDocument();
  });
});
