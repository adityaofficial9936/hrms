// @vitest-environment jsdom
import { expect, it } from "vitest";
import { render, screen, fireEvent } from "@testing-library/react";
import { ThemeSwitch, formatMoney, formatInstant } from "./Preferences";

it("retains the selected theme and announces its state", () => {
  const view = render(<ThemeSwitch />);
  fireEvent.click(screen.getByRole("button", { name: "Dark mode" }));
  expect(document.documentElement.dataset.theme).toBe("dark");
  view.unmount();
  render(<ThemeSwitch />);
  expect(screen.getByRole("button").getAttribute("aria-pressed")).toBe("true");
});
it("formats the currency of the underlying record and resolves date boundaries", () => {
  expect(formatMoney(123456, "INR", "en-IN")).toContain("1,23,456");
  expect(formatMoney(45, "USD", "en-US")).toBe("$45.00");
  const date = "2026-12-31T21:00:00Z";
  expect(formatInstant(date, "Asia/Kolkata", "en-GB")).toContain("2027");
  expect(formatInstant(date, "UTC", "en-GB")).toContain("2026");
});
