import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { describe, expect, it, vi } from "vitest";
import { Alert, Button, Card, EmptyState, Field, KeyValue, Table } from "./ui";

describe("ui kit", () => {
  it("renders a button and calls onClick", async () => {
    const onClick = vi.fn();
    render(<Button onClick={onClick}>Save</Button>);

    await userEvent.click(screen.getByRole("button", { name: "Save" }));

    expect(onClick).toHaveBeenCalledOnce();
  });

  it("renders a link when href is set and a disabled button when disabled", () => {
    const { rerender } = render(<Button href="/x/">Go</Button>);
    expect(screen.getByRole("link", { name: "Go" })).toBeInTheDocument();

    rerender(<Button href="/x/" disabled>Go</Button>);
    expect(screen.getByRole("button", { name: "Go" })).toBeDisabled();
  });

  it("connects a field label, control and error", () => {
    render(
      <Field label="Theme" error="Too short" required>
        {({ id, invalid }) => <input id={id} aria-invalid={invalid} />}
      </Field>,
    );

    expect(screen.getByLabelText(/Theme/)).toHaveAttribute("aria-invalid", "true");
    expect(screen.getByRole("alert")).toHaveTextContent("Too short");
  });

  it("renders cards, tables, key/value lists, alerts and empty states", () => {
    render(
      <>
        <Card title="Card title"><p>body</p></Card>
        <Table head={["A", "B"]}><tr><td>1</td><td>2</td></tr></Table>
        <KeyValue pairs={[["Key", "Value"]]} />
        <Alert tone="danger" title="Oops">details</Alert>
        <EmptyState title="Empty">hint</EmptyState>
      </>,
    );

    expect(screen.getByRole("heading", { name: "Card title" })).toBeInTheDocument();
    expect(screen.getByRole("columnheader", { name: "B" })).toBeInTheDocument();
    expect(screen.getByText("Value")).toBeInTheDocument();
    expect(screen.getByRole("alert")).toHaveTextContent("Oops");
    expect(screen.getByText("Empty")).toBeInTheDocument();
  });
});
