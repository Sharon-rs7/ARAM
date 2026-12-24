import React from "react";
import { describe, it, expect, vi, beforeEach } from "vitest";
import { render, screen, fireEvent, waitFor } from "@testing-library/react";
import { MemoryRouter } from "react-router-dom";
import SupportInbox from "@/pages/Admin/SupportInbox";
import api from "@/services/api";

vi.mock("@/components/common/DashboardLayout", () => ({
  default: ({ children }) => <div>{children}</div>,
}));

vi.mock("@/services/api", () => ({
  default: {
    get: vi.fn(),
    post: vi.fn(),
    patch: vi.fn(),
  },
}));

describe("Admin SupportInbox UI", () => {
  beforeEach(() => {
    vi.clearAllMocks();
    api.get.mockResolvedValue({
      data: [
        {
          id: 10,
          referenceCode: "SUP-ABCD1234",
          name: "Anitha",
          email: "anitha@example.com",
          subject: "Need case status help",
          message: "Unable to view my uploaded file",
          status: "OPEN",
          emailStatus: "FAILED",
          adminReply: null,
        },
      ],
    });
    api.patch.mockResolvedValue({
      data: {
        id: 10,
        referenceCode: "SUP-ABCD1234",
        name: "Anitha",
        email: "anitha@example.com",
        subject: "Need case status help",
        message: "Unable to view my uploaded file",
        status: "IN_PROGRESS",
        emailStatus: "FAILED",
      },
    });
    api.post.mockResolvedValue({
      data: {
        id: 10,
        referenceCode: "SUP-ABCD1234",
        name: "Anitha",
        email: "anitha@example.com",
        subject: "Need case status help",
        message: "Unable to view my uploaded file",
        status: "REPLIED",
        emailStatus: "FAILED",
        adminReply: "We have fixed your document access.",
        repliedBy: "admin@aram.local",
      },
    });
  });

  it("loads ticket from ?ticket= link, changes status, and submits reply", async () => {
    render(
      <MemoryRouter initialEntries={["/admin/support-inbox?ticket=SUP-ABCD1234"]}>
        <SupportInbox />
      </MemoryRouter>
    );

    await waitFor(() => expect(screen.getByText("Unable to view my uploaded file")).toBeTruthy());

    fireEvent.change(screen.getByLabelText("Ticket status"), { target: { value: "IN_PROGRESS" } });
    await waitFor(() => expect(api.patch).toHaveBeenCalledWith("/support/admin/tickets/10/status", { status: "IN_PROGRESS" }));

    fireEvent.change(screen.getByPlaceholderText(/Write your response/i), {
      target: { value: "We have fixed your document access." },
    });
    fireEvent.click(screen.getByText(/Send Reply/i));
    await waitFor(() =>
      expect(api.post).toHaveBeenCalledWith("/support/admin/tickets/10/reply", {
        reply: "We have fixed your document access.",
      })
    );
  });
});
