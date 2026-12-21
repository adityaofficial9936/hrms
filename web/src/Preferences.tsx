import { useEffect, useState } from "react";
import { Moon, Sun } from "lucide-react";

export function ThemeSwitch() {
  const [dark, setDark] = useState(
    () => localStorage.getItem("pc-theme") === "dark",
  );
  useEffect(() => {
    const theme = dark ? "dark" : "light";
    document.documentElement.dataset.theme = theme;
    localStorage.setItem("pc-theme", theme);
  }, [dark]);
  return (
    <button
      className="icon"
      aria-label="Dark mode"
      aria-pressed={dark}
      title={dark ? "Light mode" : "Dark mode"}
      onClick={() => setDark(!dark)}
    >
      {dark ? <Sun /> : <Moon />}
    </button>
  );
}

export function formatMoney(n: number, currency: string, locale: string) {
  return new Intl.NumberFormat(locale, { style: "currency", currency }).format(
    n,
  );
}

export function formatInstant(value: string, zone: string, locale: string) {
  return new Intl.DateTimeFormat(locale, {
    timeZone: zone,
    day: "numeric",
    month: "short",
    year: "numeric",
    hour: "2-digit",
    minute: "2-digit",
    hourCycle: "h23",
    timeZoneName: "short",
  }).format(new Date(value));
}
