import React from "react";
import { describe, it, expect, vi } from "vitest";
import { render, screen, fireEvent } from "@testing-library/react";
import { MemoryRouter, Routes, Route } from "react-router-dom";
import ProtectedRoute from "@/routes/ProtectedRoute";
import Section12EligibilityModal from "@/components/citizen/Section12EligibilityModal";

vi.mock("@/context/AuthContext", () => ({
  useAuth: () => ({
    accessToken: "fake-token",
    role: "SUPER_ADMIN",
    isAuthenticated: true,
    loading: false,
  }),
}));

vi.mock("@/context/LanguageContext", () => ({
  useLanguage: () => ({
    t: (_key, fallback) => fallback,
  }),
}));

describe("Claude Remediation Regression Tests", () => {
  it("blocks SUPER_ADMIN from accessing CITIZEN-only or GUIDE-only routes", () => {
    render(
      <MemoryRouter initialEntries={["/citizen/dashboard"]}>
        <Routes>
          <Route element={<ProtectedRoute allowedRoles={["CITIZEN"]} />}>
            <Route path="/citizen/dashboard" element={<div>Citizen Secret</div>} />
          </Route>
          <Route path="/unauthorized" element={<div>Unauthorized Page</div>} />
        </Routes>
      </MemoryRouter>
    );

    expect(screen.queryByText("Citizen Secret")).toBeNull();
    expect(screen.getByText("Unauthorized Page")).toBeTruthy();
  });

  it("includes industrial workman and custody categories in Section 12 self-check and marks result as preliminary", () => {
    const onMarkEligible = vi.fn();
    render(
      <Section12EligibilityModal
        isOpen={true}
        onClose={() => {}}
        district="Chennai"
        onMarkEligible={onMarkEligible}
      />
    );

    expect(screen.getByText(/industrial workman/i)).toBeTruthy();
    expect(screen.getByText(/person in custody/i)).toBeTruthy();
    expect(screen.getByText(/Sec\. 12\(b\)/i)).toBeTruthy();

    fireEvent.click(screen.getByText(/industrial workman/i));
    fireEvent.click(screen.getByText(/Check Preliminary Eligibility/i));

    expect(screen.getByText(/Self-Declared Preliminary Match/i)).toBeTruthy();
    expect(screen.getByText(/Pending DLSA Verification/i)).toBeTruthy();
    expect(onMarkEligible).toHaveBeenCalledWith(true);
  });
});
