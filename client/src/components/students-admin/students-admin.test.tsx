import { fireEvent, screen, waitFor, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { describe, expect, it, vi } from "vitest";
import { StudentsAdmin } from "./students-admin";
import { studentsAdminContent as c } from "@/data/students-admin/students-admin-content";
import { getServices } from "@/services";
import { renderAs } from "@/test-utils/render";

const marta = { userId: 1, role: "PROFESSOR" as const, admin: true };
const HEADER = "student_number,full_name,email,username";
const goodCsv = `${HEADER}\nA101,Student X,student.x@students.example,student.x\n000001,Ana Silva,ana@students.example,ana\n`;
const badCsv = `${HEADER}\nA101,Student X,student.x@students.example,student.x\nA104,Student W,not-an-email,student.w\n`;

async function chooseFile(content: string, name = "students.csv") {
  const input = await screen.findByLabelText(c.fileLabel);
  fireEvent.change(input, { target: { files: [new File([content], name)] } });
}

const card = (title: string | RegExp) => within(screen.getByRole("heading", { name: title }).closest("section")!);

describe("StudentsAdmin", () => {
  it("lists students with paging", async () => {
    renderAs("marta", <StudentsAdmin />);

    expect(await screen.findByRole("heading", { level: 1, name: c.title })).toBeInTheDocument();
    const accounts = card(c.searchCard);
    expect(await accounts.findByRole("row", { name: /Ana Silva/ })).toBeInTheDocument();
    expect(screen.getByText(c.count(18))).toBeInTheDocument();
    expect(screen.getByText(c.pageOf(1, 2))).toBeInTheDocument();
    expect(accounts.queryByRole("row", { name: /Rosa Vaz/ })).not.toBeInTheDocument();

    await userEvent.click(screen.getByRole("button", { name: c.next }));

    expect(await accounts.findByRole("row", { name: /Rosa Vaz/ })).toBeInTheDocument();
    expect(screen.getByText(c.pageOf(2, 2))).toBeInTheDocument();
  });

  it("searches students", async () => {
    renderAs("marta", <StudentsAdmin />);
    await screen.findByRole("heading", { name: c.searchCard });
    const accounts = card(c.searchCard);
    await accounts.findByRole("row", { name: /Ana Silva/ });

    await userEvent.type(screen.getByLabelText(c.search), "paulo");

    await waitFor(() => expect(accounts.queryByRole("row", { name: /Ana Silva/ })).not.toBeInTheDocument());
    expect(accounts.getByRole("row", { name: /Paulo Reis/ })).toBeInTheDocument();
  });

  it("deactivates and reactivates an account", async () => {
    renderAs("marta", <StudentsAdmin />);

    await userEvent.click(await screen.findByRole("button", { name: `${c.deactivate} Ana Silva` }));

    expect(await screen.findByText(c.statusChanged("Ana Silva", false))).toBeInTheDocument();
    expect(await screen.findByRole("button", { name: `${c.reactivate} Ana Silva` })).toBeInTheDocument();
    expect((await getServices().students.listStudents({ active: false })).items.map((s) => s.fullName)).toEqual(["Ana Silva"]);
  });

  it("validates the registration form", async () => {
    renderAs("marta", <StudentsAdmin />);
    await screen.findByRole("heading", { name: c.registerCard });

    await userEvent.click(screen.getByRole("button", { name: c.register }));

    expect(await screen.findByText("Up to 32 letters or digits")).toBeInTheDocument();
    expect(screen.getByText("Enter a valid email address")).toBeInTheDocument();
    expect(screen.getByText("8 to 72 characters")).toBeInTheDocument();
  });

  it("registers a student", async () => {
    renderAs("marta", <StudentsAdmin />);
    await screen.findByRole("heading", { name: c.registerCard });

    await userEvent.type(screen.getByLabelText(new RegExp(c.fields.studentNumber)), "A000301");
    await userEvent.type(screen.getByLabelText(new RegExp(c.fields.fullName)), "Student New");
    await userEvent.type(screen.getByLabelText(new RegExp(`^${c.fields.email}`)), "new@students.example");
    await userEvent.type(screen.getByLabelText(new RegExp(c.fields.username)), "student.new");
    await userEvent.type(screen.getByLabelText(new RegExp(c.fields.password)), "long-enough-1");
    await userEvent.click(screen.getByRole("button", { name: c.register }));

    expect(await screen.findByText(c.registered("Student New"))).toBeInTheDocument();
    expect((await getServices().students.listStudents({ q: "A000301" })).totalElements).toBe(1);
  });

  it("removes a student from the selected edition and enrols them again", async () => {
    renderAs("marta", <StudentsAdmin />);
    await screen.findByRole("heading", { name: new RegExp(c.enrolmentCard) });
    const enrolment = card(new RegExp(c.enrolmentCard));
    await enrolment.findByRole("row", { name: /Quim Barros/ });

    await userEvent.click(screen.getByRole("button", { name: `${c.remove} Quim Barros` }));

    expect(await screen.findByText(c.removed("Quim Barros"))).toBeInTheDocument();
    await waitFor(() => expect(enrolment.queryByRole("row", { name: /Quim Barros/ })).not.toBeInTheDocument());

    await userEvent.selectOptions(screen.getByLabelText(c.enrolLabel), await screen.findByRole("option", { name: /Quim Barros/ }));
    await userEvent.click(screen.getByRole("button", { name: c.enrolButton }));

    expect(await screen.findByText(c.enrolled("Quim Barros"))).toBeInTheDocument();
    expect(await enrolment.findByRole("row", { name: /Quim Barros/ })).toBeInTheDocument();
  });

  it("checks an uploaded file first and shows a row-by-row report without saving", async () => {
    renderAs("marta", <StudentsAdmin />);

    await chooseFile(badCsv);

    const report = within((await screen.findByText(/Check result/)).closest("div")!);
    expect(await report.findByRole("row", { name: /A101/ })).toHaveTextContent(c.statusLabels.CREATED);
    expect(report.getByRole("row", { name: /A104/ })).toHaveTextContent("email is not a valid address");
    expect(screen.getByText(c.summary(2, 1, 0, 1))).toBeInTheDocument();
    expect(screen.getByText(c.blocked)).toBeInTheDocument();
    expect(screen.getByRole("button", { name: c.commit })).toBeDisabled();
    expect((await getServices().students.listStudents({ q: "A101" })).totalElements).toBe(0);
  });

  it("shows the server's message when the file itself is unusable", async () => {
    renderAs("marta", <StudentsAdmin />);

    await chooseFile("name,email\nA,b@c.de\n");

    expect(await screen.findByText(/Missing required column\(s\)/)).toBeInTheDocument();
  });

  it("commits a clean file and shows the one-time passwords with copy and download", async () => {
    const writeText = vi.fn().mockResolvedValue(undefined);
    Object.defineProperty(navigator, "clipboard", { value: { writeText }, configurable: true });
    URL.createObjectURL = vi.fn(() => "blob:passwords");
    URL.revokeObjectURL = vi.fn();
    const click = vi.spyOn(HTMLAnchorElement.prototype, "click").mockImplementation(() => undefined);
    renderAs("marta", <StudentsAdmin />);
    await chooseFile(goodCsv);

    await userEvent.click(await screen.findByRole("button", { name: c.commit }));

    expect(await screen.findByText(c.imported(1, 1))).toBeInTheDocument();
    expect(screen.getByText(c.passwordsWarning)).toBeInTheDocument();
    const passwords = card(c.importCard);
    const row = await passwords.findByRole("row", { name: /student\.x/ });
    const password = within(row).getByText(/^[A-Za-z0-9]{12}$/).textContent!;

    await userEvent.click(screen.getByRole("button", { name: c.copyAll }));
    expect(writeText).toHaveBeenCalledWith(expect.stringContaining(password));
    expect(await screen.findByText(c.copied)).toBeInTheDocument();

    await userEvent.click(screen.getByRole("button", { name: c.download }));
    expect(URL.createObjectURL).toHaveBeenCalledOnce();
    expect(click).toHaveBeenCalledOnce();

    await userEvent.click(screen.getByRole("button", { name: c.hidePasswords }));
    expect(screen.queryByText(c.passwordsWarning)).not.toBeInTheDocument();
    expect((await getServices().students.listStudents({ q: "student.x" })).totalElements).toBe(1);
    expect(marta.admin).toBe(true);
    click.mockRestore();
  });
});
