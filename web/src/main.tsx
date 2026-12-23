import { Integrations, Drafts } from "./Integrations";
import { Cable, NotebookPen } from "lucide-react";
import { Subscription } from "./Subscription";
import { CreditCard } from "lucide-react";
import { Analytics } from "./Analytics";
import { Lifecycle } from "./Lifecycle";
import { DoorOpen, HeartPulse, ChartNoAxesCombined } from "lucide-react";
import { Portal } from "./Portal";
import {
  PanelsTopLeft,
  UsersRound,
  MessagesSquare,
  Megaphone,
} from "lucide-react";
import { Learning, Performance } from "./Development";
import { Operations } from "./Operations";
import { ReceiptText, Monitor, Timer, GraduationCap } from "lucide-react";
import { Payroll } from "./Payroll";
import { LeavePanel, LeaveFields } from "./Leave";
import { Attendance } from "./Attendance";
import { Documents } from "./Documents";
import { Joining } from "./Joining";
import { FolderLock, UserPlus } from "lucide-react";
import { Careers } from "./Careers";
import {
  JobFields,
  FileView,
  Assessments,
  HiringReport,
  OpportunityList,
} from "./Hiring";
import { FileQuestion, ChartColumn, Briefcase } from "lucide-react";
import { Approvals } from "./Approvals";
import { ClipboardCheck } from "lucide-react";
import {
  Organization,
  DepartmentFields,
  Assignment,
  ImportFields,
  Profile,
} from "./Workforce";
import { Network, FileUp } from "lucide-react";
import { CompanyLogin } from "./CompanyLogin";
import { ThemeSwitch, formatMoney, formatInstant } from "./Preferences";
if ("serviceWorker" in navigator)
  navigator.serviceWorker
    .register("/sw.js")
    .catch(() => console.warn("Offline page unavailable"));
import { useState, useEffect, FormEvent, ReactNode } from "react";
import { createRoot } from "react-dom/client";
import {
  LayoutDashboard,
  Users,
  Building2,
  BriefcaseBusiness,
  ContactRound,
  Clock3,
  CalendarDays,
  Wallet,
  Target,
  ShieldCheck,
  PanelLeft,
  Search,
  Bell,
  ChevronDown,
  Plus,
  ArrowUpRight,
  ArrowRight,
  UserCheck,
  CalendarClock,
  X,
  LogOut,
  Download,
  Check,
  Menu,
  ChevronRight,
  Printer,
  UserCircle,
  CalendarCheck,
  Layers3,
  BarChart3,
  LucideIcon,
} from "lucide-react";
import "@fontsource-variable/inter";
import "./style.css";
import { Landscape } from "./Scenery";

type Row = Record<string, any>;
type Data = {
  settings: Row;
  catalog: Row[];
  pendingProfiles?: number[];
  authenticator?: boolean;
  company?: string;
  slug?: string;
  me: Row;
  today: string;
  employees: Row[];
  departments: Row[];
  leaves: Row[];
  attendance: Row[];
  agencies: Row[];
  internalJobs: Row[];
  reviewers?: Row[];
  assessments?: Row[];
  jobs?: Row[];
  applications?: Row[];
  reviews: Row[];
  payroll: Row[];
  audit?: Row[];
};
type Field = string | [string, string | string[] | Row[]];
type Modal = {
  title: string;
  path?: string;
  fields?: Field[];
  item?: Row;
  patch?: boolean;
  body?: ReactNode;
  submit?: string;
};
const pages: Record<string, [string, LucideIcon, string, string]> = {
  home: ["Dashboard", LayoutDashboard, "", "Workspace"],
  "self-service": ["My workspace", PanelsTopLeft, "", "Workspace"],
  team: ["My team", UsersRound, "", "Workspace"],
  helpdesk: ["Helpdesk", MessagesSquare, "", "Workspace"],
  community: ["Community", Megaphone, "", "Workspace"],
  employees: [
    "Employees",
    Users,
    "name department manager joined active",
    "Workspace",
  ],
  departments: [
    "Departments",
    Building2,
    "name parent_name members",
    "Workspace",
  ],
  organization: ["Organization", Network, "", "Workspace"],
  approvals: ["Approvals", ClipboardCheck, "", "Workspace"],
  attendance: [
    "Attendance",
    Clock3,
    "name work_day arrival departure hours",
    "Workspace",
  ],
  leaves: [
    "Leave requests",
    CalendarDays,
    "name kind starts ends days reason status review_stage policy_date",
    "Workspace",
  ],
  jobs: [
    "Job openings",
    BriefcaseBusiness,
    "title department location assigned status",
    "Recruitment",
  ],
  applications: [
    "Candidates",
    ContactRound,
    "name email title stage",
    "Recruitment",
  ],
  interviews: [
    "Interviews",
    CalendarClock,
    "name title interview email",
    "Recruitment",
  ],
  tests: ["Assessments", FileQuestion, "", "Recruitment"],
  hiringReport: ["Hiring analytics", ChartColumn, "", "Recruitment"],
  drafts: ["Drafts", NotebookPen, "", "Recruitment"],
  opportunities: ["Internal roles", Briefcase, "", "Recruitment"],
  joining: ["Onboarding", UserPlus, "", "People"],
  documents: ["Documents", FolderLock, "", "People"],
  payroll: [
    "Payroll",
    Wallet,
    "name period basic allowances deductions net",
    "Management",
  ],
  reviews: [
    "Performance",
    Target,
    "name goal due feedback rating",
    "Management",
  ],
  learning: ["Learning", GraduationCap, "", "Management"],
  expenses: ["Expenses", ReceiptText, "", "Operations"],
  projects: ["Project time", Timer, "", "Operations"],
  benefits: ["Benefits", HeartPulse, "", "Operations"],
  exits: ["Offboarding", DoorOpen, "", "Operations"],
  planning: ["Workforce planning", ChartNoAxesCombined, "", "Operations"],
  assets: ["Assets", Monitor, "", "Operations"],
  integrations: ["Integrations", Cable, "", "Management"],
  subscription: ["Subscription", CreditCard, "", "Management"],
  reports: ["Reports", BarChart3, "", "Management"],
  audit: ["Audit log", ShieldCheck, "actor event created", "Management"],
};
const labels: Record<string, string> = {
  name: "Name",
  access_role: "Access role",
  joined: "Joining date",
  active: "Status",
  kind: "Leave type",
  starts: "Start date",
  ends: "End date",
  parent_name: "Parent department",
  employment_type: "Type",
  manager: "Reports to",
  employee: "Employee",
  work_day: "Date",
  arrival: "Check in",
  departure: "Check out",
  review_stage: "Review stage",
  policy_date: "Policy effective",
  until: "Delegate through",
  title: "Job title",
  interview: "Interview time (IST)",
  panel: "Interview panel",
  label: "Round name",
  job: "Position",
  net: "Net pay",
  period: "Month",
  otp: "Six-digit authenticator code",
  current: "Current password",
  password: "Password",
};
const label = (s: string) =>
  labels[s] || s.charAt(0).toUpperCase() + s.slice(1);
const locale = localStorage.getItem("pc-locale") || "en-IN";
const zone = localStorage.getItem("pc-zone") || "Asia/Kolkata";
const date = (
  s: string,
  opts: Intl.DateTimeFormatOptions = {
    day: "numeric",
    month: "short",
    year: "numeric",
  },
) => new Date(s.slice(0, 10) + "T12:00").toLocaleDateString(locale, opts);
const time = (s: string) => s.slice(11, 16);
const money = (n: number) => formatMoney(n, "INR", locale);
const initials = (name: string) =>
  name
    .split(" ")
    .map((x) => x[0])
    .join("")
    .slice(0, 2)
    .toUpperCase();
function Avatar({ name }: { name: string }) {
  return (
    <span className={"avatar c" + (name.charCodeAt(0) % 5)}>
      {initials(name)}
    </span>
  );
}
function Logo() {
  return (
    <div className="logo">
      <svg width="33" height="34" viewBox="0 0 36 36" fill="currentColor">
        <circle cx="18" cy="6" r="5" />
        <circle cx="5" cy="12" r="4" />
        <circle cx="31" cy="12" r="4" />
        <path d="M1 19Q17 18 17 34Q2 34 1 19M35 19Q19 18 19 34Q34 34 35 19M11 14Q18 10 25 14L18 22Z" />
      </svg>
      PeopleCore
    </div>
  );
}
let shared = false,
  accessToken = "",
  activeCompany = "",
  activeSession = "",
  slug = "";
let channel: BroadcastChannel | undefined;
const publicSlug = new URLSearchParams(location.search).get("company") || "";
let renewal: Promise<void> | undefined;
async function renew() {
  if (!renewal)
    renewal = (async () => {
      const refresh = async () => {
        const result = await api("auth/refresh", {});
        if (
          activeSession &&
          (result.company !== activeCompany || result.session !== activeSession)
        ) {
          location.reload();
          throw Error("Session expired");
        }
        accessToken = result.accessToken;
      };
      if (navigator.locks)
        await navigator.locks.request("peoplecore-refresh", refresh);
      else await refresh();
    })().finally(() => {
      renewal = undefined;
    });
  return renewal;
}
let csrf = "",
  demo = false;
async function api(
  path: string,
  body?: Row,
  patch = false,
  retried = false,
): Promise<any> {
  const upload =
    body instanceof FormData
      ? body
      : body?.fileData instanceof FormData
        ? body.fileData
        : null;
  const publicUpload = path === "careers/documents";
  const download = path.endsWith("/download");
  const login = path === "auth/login" && !shared;
  const protectedRoute =
    shared &&
    ![
      "session",
      "auth/refresh",
      "auth/login",
      "auth/verify",
      "careers",
      "careers/portal",
      "careers/documents",
    ].includes(path);
  if (
    shared &&
    (path === "careers" || path === "careers/portal" || publicUpload)
  )
    path += "?company=" + encodeURIComponent(slug || publicSlug);

  const r = await fetch("/api/v1/" + path, {
    method: body ? (patch ? "PATCH" : "POST") : "GET",
    headers: {
      "X-CSRF-TOKEN": csrf,
      ...(protectedRoute && accessToken
        ? { Authorization: "Bearer " + accessToken }
        : {}),
      ...(publicUpload ? { "X-Application-Code": body!.code.trim() } : {}),
      ...(upload
        ? {}
        : {
            "Content-Type": login
              ? "application/x-www-form-urlencoded"
              : "application/json",
          }),
    },
    body: upload
      ? upload
      : body
        ? login
          ? new URLSearchParams(body)
          : JSON.stringify(body)
        : undefined,
  });
  if (r.status === 401 && protectedRoute && !retried) {
    await renew();
    return api(path, body, patch, true);
  }
  if (r.status === 401 && path === "auth/verify")
    throw Error("Invalid or expired code. Check your details and try again.");
  if (r.status === 401 && !login) throw Error("Session expired");
  if (download && r.ok) return r.blob();
  const result = await r.json().catch(() => null);
  if (!r.ok)
    throw Error(
      result?.detail ||
        result?.message ||
        (
          {
            401: "Email or password incorrect",
            403: "Access denied or session expired",
            429: "Please wait a minute before trying again",
          } as Row
        )[r.status] ||
        "Check your details and try again.",
    );
  return result;
}
async function session() {
  const info = await api("session");
  csrf = info.csrf;
  demo = info.demo;
  shared = info.shared;
  if (shared && !channel && typeof BroadcastChannel !== "undefined") {
    channel = new BroadcastChannel("peoplecore-session");
    channel.onmessage = () => location.reload();
  }
}
function App() {
  const [d, set] = useState<Data>(),
    [ready, loaded] = useState(false),
    [error, fail] = useState(""),
    [busy, wait] = useState(false),
    [message, toast] = useState("");
  const [page, change] = useState("home"),
    [menu, toggle] = useState(""),
    [small, collapse] = useState(false),
    [modal, show] = useState<Modal>(),
    [query, search] = useState(""),
    [filter, select] = useState(""),
    [offset, skip] = useState(0),
    [sort, order] = useState(""),
    [week, range] = useState(7);
  const [status, statusFilter] = useState("");
  const [companies, setCompanies] = useState<Row[]>([]);
  const [applicant, inspect] = useState<number>();
  const [careers, publicJobs] = useState<Row[]>();
  const [unread, count] = useState(0),
    [inboxTab, startInbox] = useState("To review");
  useEffect(() => {
    if (!d || page === "approvals") return;
    let live = true;
    const update = () =>
      api("notifications/unread")
        .then((value) => {
          if (live) count(value.unread);
        })
        .catch(() => {
          if (live) count(0);
        });
    update();
    const interval = setInterval(() => {
      if (!document.hidden) update();
    }, 30000);
    return () => {
      live = false;
      clearInterval(interval);
    };
  }, [d, page]);
  async function refresh() {
    const snapshot = await api("workspace");
    if (shared) {
      activeCompany = snapshot.company;
      activeSession = snapshot.session;
      slug = snapshot.slug;
      setCompanies(await api("memberships"));
    }
    set(snapshot);
  }
  async function init() {
    try {
      await session();
      if (location.hash === "#careers") {
        publicJobs(await api("careers"));
        return;
      }
      try {
        if (shared) await renew();
        await refresh();
      } catch (e: any) {
        if (e.message !== "Session expired") throw e;
        if (demo && !sessionStorage.signedOut)
          await login({
            username: "admin@example.test",
            password: "PeopleCore-demo",
          });
      }
    } catch (e: any) {
      fail(e.message);
    } finally {
      loaded(true);
    }
  }
  async function login(values: Row) {
    await api("auth/login", values);
    await session();
    await refresh();
    sessionStorage.removeItem("signedOut");
  }
  useEffect(() => {
    init();
    const esc = (e: KeyboardEvent) => {
      if (e.key === "Escape") {
        show(undefined);
        toggle("");
        fail("");
      }
    };
    window.addEventListener("keydown", esc);
    return () => window.removeEventListener("keydown", esc);
  }, []);
  useEffect(() => {
    if (message) {
      const t = setTimeout(() => toast(""), 3300);
      return () => clearTimeout(t);
    }
  }, [message]);
  useEffect(() => {
    if (!modal && !menu) return;
    const panel = document.querySelector<HTMLElement>(
      modal ? "[role=dialog]" : ".popup",
    );
    if (!panel) return;
    const previous = document.activeElement as HTMLElement;
    const targets = () =>
      Array.from(
        panel.querySelectorAll<HTMLElement>(
          "button:not(:disabled),input:not([type=hidden]),select,textarea,a[href]",
        ),
      );
    const first =
      panel.querySelector<HTMLElement>(
        "input:not([type=hidden]),select,textarea",
      ) || targets()[0];
    first?.focus();
    function cycle(e: KeyboardEvent) {
      if (e.key !== "Tab") return;
      const list = targets();
      const edge = e.shiftKey ? 0 : list.length - 1;
      if (document.activeElement === list[edge]) {
        e.preventDefault();
        list[e.shiftKey ? list.length - 1 : 0]?.focus();
      }
    }
    document.addEventListener("keydown", cycle);
    return () => {
      document.removeEventListener("keydown", cycle);
      previous?.focus();
    };
  }, [menu, modal]);
  const [mobile, setMobile] = useState(
    () => window.matchMedia("(max-width: 900px)").matches,
  );
  useEffect(() => {
    const media = window.matchMedia("(max-width: 900px)");
    const resize = () => {
      setMobile(media.matches);
      collapse(false);
    };
    media.addEventListener("change", resize);
    return () => media.removeEventListener("change", resize);
  }, []);
  useEffect(() => {
    if (!mobile || !small || modal || menu) return;
    const trigger = document.getElementById("navigation-toggle");
    const sidebar = document.getElementById("workspace-navigation");
    if (!sidebar || !trigger) return;
    const items = Array.from(
      sidebar.querySelectorAll<HTMLElement>("select,button:not(:disabled)"),
    );
    const first = items[0],
      last = items.at(-1);
    sidebar.querySelector<HTMLElement>('[aria-current="page"]')?.focus();
    function handle(e: KeyboardEvent) {
      if (e.key === "Escape") {
        collapse(false);
        trigger?.focus();
      }
      if (e.key !== "Tab") return;
      const current = document.activeElement;
      if (
        current === trigger ||
        (e.shiftKey ? current === first : current === last)
      ) {
        e.preventDefault();
        (current === trigger ? (e.shiftKey ? last : first) : trigger)?.focus();
      }
    }
    document.addEventListener("keydown", handle);
    return () => document.removeEventListener("keydown", handle);
  }, [small, mobile, modal, menu]);
  function focusContent() {
    document
      .getElementById("workspace-content")
      ?.focus({ preventScroll: true });
  }
  function go(p: string, q = "") {
    startInbox("To review");
    inspect(undefined);
    change(p);
    statusFilter("");
    toggle("");
    search(q);
    skip(0);
    select("");
    order("");
    fail("");
    if (innerWidth < 901) collapse(false);
    requestAnimationFrame(focusContent);
    window.scrollTo(0, 0);
  }
  function open(m: Modal) {
    toggle("");
    fail("");
    show(m);
  }
  async function save(e: FormEvent<HTMLFormElement>) {
    e.preventDefault();
    if (busy) return;
    const values = Object.fromEntries(new FormData(e.currentTarget));
    wait(true);
    fail("");
    try {
      if (!modal) await login(values);
      else {
        if (modal.path === "auth/authenticator") {
          const setup = await api(modal.path, values);
          open({
            title: "Connect authenticator",
            body: (
              <>
                <p>
                  Add this setup key manually in your authenticator app. Keep it
                  private.
                </p>
                <code style={{ overflowWrap: "anywhere" }}>{setup.secret}</code>
              </>
            ),
            fields: ["otp"],
            path: "auth/confirm",
            submit: "Enable authenticator",
          });
          return;
        }
        const payload: Row = { ...modal.item, ...values };
        if (modal.path === "leaves")
          payload.hours = payload.hours ? Number(payload.hours) : null;
        if (modal.path === "leaves/policies") {
          for (const field of [
            "monthly",
            "probationAllowed",
            "sandwich",
            "twoStep",
          ])
            payload[field] = payload[field] === "true";
        }
        if (modal.path === "organization/settings")
          payload.working_days = new FormData(e.currentTarget)
            .getAll("working_days")
            .map(Number);
        if (modal.path?.endsWith("/assignment")) {
          payload.manager_id = payload.manager_id
            ? Number(payload.manager_id)
            : null;
          payload.probation_end = payload.probation_end || null;
        }
        const result = await api(modal.path!, payload, modal.patch);
        if (shared && modal.path === "password") {
          channel?.postMessage("signed-out");
          location.reload();
          return;
        }
        if (d) await refresh();
        skip(0);
        show(undefined);
        toast(
          modal.path === "employees/import"
            ? result.created + " imported · " + result.skipped + " skipped"
            : careers
              ? "Application received"
              : "Changes saved",
        );
      }
    } catch (e: any) {
      fail(e.message);
      if (e.message === "Session expired") {
        set(undefined);
        go("home");
        show(undefined);
        await session();
      }
    } finally {
      wait(false);
    }
  }
  function fields(items: Field[]) {
    return items.map((f) => {
      const [key, type] = typeof f === "string" ? [f, "text"] : f;
      return (
        <label key={key}>
          {key === "interview" ? "Interview time (IST)" : label(key)}
          {Array.isArray(type) ? (
            <select required name={key} defaultValue={modal?.item?.[key] ?? ""}>
              <option disabled value="">
                Choose {label(key).toLowerCase()}
              </option>
              {type.map((x) =>
                typeof x === "string" ? (
                  <option key={x}>{x}</option>
                ) : (
                  <option key={x.id} value={x.id}>
                    {x.name} · #{x.id}
                  </option>
                ),
              )}
            </select>
          ) : (
            <input
              required
              name={key}
              type={type}
              list={key === "title" ? "designations" : undefined}
              defaultValue={modal?.item?.[key]}
              min={type === "number" ? 0 : undefined}
              step={type === "number" ? ".01" : undefined}
              maxLength={
                ["reason", "goal", "feedback"].includes(key) ? 400 : 100
              }
              minLength={key === "password" ? 12 : undefined}
            />
          )}
        </label>
      );
    });
  }
  const overlay = (
    <>
      {message && (
        <div className="toast" role="status">
          {message}
        </div>
      )}
      {modal && (
        <div
          className="shade"
          onMouseDown={(e) => {
            if (e.target === e.currentTarget && !busy) show(undefined);
          }}
        >
          <form
            key={modal.title}
            role="dialog"
            aria-modal="true"
            aria-label={modal.title}
            className="modal"
            onSubmit={save}
          >
            <div className="row">
              <h2>{modal.title}</h2>
              <button
                type="button"
                className="icon"
                aria-label="Close"
                onClick={() => {
                  show(undefined);
                  fail("");
                }}
              >
                <X />
              </button>
            </div>
            <datalist id="designations">
              {d?.catalog
                .filter((x) => x.kind === "Designation")
                .map((x) => (
                  <option key={x.id}>{x.name}</option>
                ))}
            </datalist>
            {modal.body}
            {fields(modal.fields || [])}
            {error && (
              <p className="error" role="alert">
                {error}
              </p>
            )}
            {modal.path && (
              <button className="primary" disabled={busy}>
                {modal.submit || "Save changes"}
              </button>
            )}
          </form>
        </div>
      )}
    </>
  );
  if (!ready)
    return (
      <div className="center" role="status">
        Opening PeopleCore…
      </div>
    );
  if (careers) return <Careers jobs={careers} logo={<Logo />} api={api} />;
  if (!d && shared)
    return (
      <CompanyLogin
        brand={<Logo />}
        send={api}
        signedIn={async (token) => {
          accessToken = token;
          activeCompany = "";
          activeSession = "";
          await refresh();
          channel?.postMessage("signed-in");
        }}
      />
    );
  if (!d)
    return (
      <div className="center">
        <form className="modal" onSubmit={save}>
          <Logo />
          <h1>Welcome back</h1>
          <label>
            Work email
            <input
              required
              type="email"
              name="username"
              defaultValue={demo ? "admin@example.test" : ""}
            />
          </label>
          <label>
            Password
            <input required type="password" name="password" />
          </label>
          {error && (
            <p className="error" role="alert">
              {error}
            </p>
          )}
          <button className="primary" disabled={busy}>
            Sign in
          </button>
          <a
            href="/#careers"
            onClick={() => setTimeout(() => location.reload(), 20)}
          >
            View open positions
          </a>
        </form>
      </div>
    );
  const { me, today, employees, attendance, leaves, departments } = d;
  const admin = me.access_role === "ADMIN",
    hr = admin || me.access_role === "HR",
    lead = hr || me.access_role === "MANAGER",
    hiring = !!d.jobs;
  const active = employees.filter((e) => e.active),
    present = attendance.filter((a) => a.work_day === today),
    pending = leaves.filter((l) => l.status === "Pending"),
    jobs = d.jobs?.filter((j) => j.status === "Open") || [];
  const interviews = (d.applications || [])
    .filter((c) => c.stage === "Interview")
    .sort((a, b) => a.interview.localeCompare(b.interview));

  const byId = new Map(employees.map((r) => [r.id, r]));
  const canEdit = (r: Row) => hr && (admin || r.access_role === "EMPLOYEE");
  async function profile(r: Row) {
    try {
      const self = me.id === r.id;
      const detail = self || hr ? await api("profiles/" + r.id) : undefined;
      open({
        title: r.name,
        body: (
          <Profile
            r={r}
            detail={detail}
            self={self}
            hr={hr}
            open={open}
            manager={byId.get(r.manager_id)}
            canEdit={canEdit(r)}
          />
        ),
      });
    } catch (e: any) {
      toast(e.message);
    }
  }
  const data: Record<string, Row[]> = {
    ...Object.fromEntries(
      Object.entries(d).filter(([, v]) => Array.isArray(v)),
    ),
    employees: employees.map((e) => ({
      ...e,
      employee_code: e.employee_code || "EMP-" + e.id,
      manager: byId.get(e.manager_id)?.name,
    })),
    departments: departments.map((t) => ({
      ...t,
      members: active.filter((e) => e.department === t.name).length,
    })),
    interviews,
    attendance: attendance.map((a) => ({
      ...a,
      hours:
        a.minutes_worked != null
          ? (a.minutes_worked / 60).toFixed(2)
          : a.departure
            ? (
                (Date.parse(a.departure) - Date.parse(a.arrival)) /
                3600000
              ).toFixed(2)
            : null,
    })),
  };
  const links = Object.keys(pages).filter(
    (k) =>
      !(
        [
          "applications",
          "jobs",
          "interviews",
          "tests",
          "hiringReport",
          "drafts",
        ].includes(k) && !hiring
      ) &&
      !(["audit", "integrations"].includes(k) && !admin) &&
      !(k === "planning" && !hr) &&
      !(k === "team" && me.access_role !== "MANAGER"),
  );
  const teams = departments.map((t) => t.name);
  const member: Field[] = [
    "name",
    ["department", teams],
    "title",
    ["joined", "date"],
  ];
  const create: Record<string, Modal> = {
    leaves: {
      title: "Request leave",
      path: "leaves",
      body: <LeaveFields api={api} />,
      submit: "Submit request",
    },
    ...(admin
      ? {
          departments: {
            title: "Add department",
            path: "departments",
            body: <DepartmentFields teams={teams} />,
          },
        }
      : {}),
    ...(hr
      ? {
          employees: {
            title: "Add employee",
            path: "employees",
            fields: [
              ...member,
              ["email", "email"],
              [
                "access_role",
                admin
                  ? ["EMPLOYEE", "MANAGER", "HR", "RECRUITER", "ADMIN"]
                  : ["EMPLOYEE"],
              ],
              ...(!shared ? [["password", "password"] as Field] : []),
            ],
            body: (
              <small>
                {shared
                  ? "The employee can activate their account with a code sent to their work email."
                  : "Set an initial password of at least 12 characters."}
              </small>
            ),
            submit: "Create employee",
          },
          payroll: {
            title: "Generate payslip",
            path: "payroll/generate",
            fields: [
              ["employee", active],
              ["period", "month"],
              ["basic", "number"],
              ["allowances", "number"],
              ["deductions", "number"],
            ],
            body: (
              <small>Simulation in INR. Excludes statutory calculations.</small>
            ),
          },
        }
      : {}),
    ...(hiring
      ? {
          jobs: {
            title: "Post a job",
            path: "jobs",
            fields: ["title", ["department", teams], "location"],
            body: (
              <JobFields
                reviewers={d.reviewers || []}
                me={me.id}
                hr={hr}
                currency={d.settings.currency}
              />
            ),
            submit: "Save opening",
          },
          applications: {
            title: "Add candidate",
            path: "applications/manual",
            body: (
              <>
                <label>
                  Registered agency
                  <select name="agency">
                    <option value="">Direct sourcing</option>
                    {d.agencies
                      .filter((a) => a.active)
                      .map((a) => (
                        <option key={a.id} value={a.id}>
                          {a.name}
                        </option>
                      ))}
                  </select>
                </label>
                <label>
                  Source
                  <input
                    name="source"
                    maxLength={100}
                    defaultValue="Recruiter"
                  />
                </label>
              </>
            ),
            fields: [
              ["job", jobs.map((j) => ({ ...j, name: j.title }))],
              "name",
              ["email", "email"],
            ],
          },
        }
      : {}),
    ...(lead
      ? {
          reviews: {
            title: "Assign goal",
            path: "reviews",
            fields: [
              ["employee", active.filter((e) => e.id !== me.id)],
              "goal",
              ["due", "date"],
            ],
          },
        }
      : {}),
  };
  function actions(p: string, r: Row) {
    const button = (title: string, m: Partial<Modal>, icon?: ReactNode) => (
      <button
        key={title}
        title={title}
        aria-label={title}
        className={icon ? "square " + title : "text"}
        onClick={() =>
          open({
            title,
            body: (
              <p>
                {r.name || r.title} · {r.reason || r.email || r.location}
              </p>
            ),
            submit: title,
            ...m,
          })
        }
      >
        {icon || title}
      </button>
    );
    const path = p + "/" + r.id;
    if (p === "leaves") {
      const day = new Intl.DateTimeFormat("sv-SE", {
        timeZone: d!.settings.zone,
      }).format(new Date());
      if (
        r.employee === me.id &&
        (r.status === "Pending" || (r.status === "Approved" && r.starts > day))
      )
        return button("Cancel request", {
          path: path + "/cancel",
          patch: true,
        });
      const eligible = (e: Row) =>
        e.id !== r.employee &&
        e.id !== r.first_reviewer &&
        ((["ADMIN", "HR"].includes(e.access_role) &&
          r.review_stage !== "Manager") ||
          (e.access_role === "MANAGER" &&
            r.review_stage !== "HR" &&
            e.department === byId.get(r.employee)?.department));
      if (
        r.status !== "Pending" ||
        !eligible(me) ||
        (r.delegate_id && r.delegate_id !== me.id && r.delegated_until >= day)
      )
        return null;
      const peers = active.filter((e) => e.id !== me.id && eligible(e));
      return (
        <>
          {button(
            "Approve",
            { path: path + "/approve", patch: true },
            <Check />,
          )}
          {button("Reject", { path: path + "/reject", patch: true }, <X />)}
          {!r.delegate_id &&
            peers.length > 0 &&
            button("Delegate", {
              path: path + "/delegate",
              fields: [
                ["employee", peers],
                ["until", "date"],
              ],
            })}
        </>
      );
    }
    if (p === "departments" && admin)
      return button("Set parent", {
        path: "departments",
        patch: true,
        body: <DepartmentFields teams={teams} row={r} />,
        submit: "Save",
      });
    if (p === "employees" && hr && r.active)
      return (
        <>
          {canEdit(r) &&
            button("Assign", {
              path: "profiles/" + r.id + "/assignment",
              body: <Assignment r={r} active={active} items={d!.catalog} />,
              submit: "Save assignment",
            })}
          {(admin || r.access_role === "EMPLOYEE") &&
            button("Edit", {
              path,
              patch: true,
              item: r,
              fields: member,
              submit: "Save changes",
            })}
          {admin &&
            r.id !== me.id &&
            button("Deactivate", { path: path + "/deactivate" })}
        </>
      );
    if (p === "jobs")
      return (
        <>
          {r.status === "Open" &&
            button("Close position", { path: path + "/close" })}
          {hr &&
            r.status === "Pending" &&
            me.id !== r.requested_by &&
            ["approve", "reject"].map((action) =>
              button(
                action === "approve" ? "Approve budget" : "Reject requisition",
                {
                  path: path + "/manage",
                  item: { action },
                  body: (
                    <p>
                      {r.title} · {r.department} ·{" "}
                      {r.budget
                        ? r.currency + " " + r.budget
                        : "No budget specified"}
                      <br />
                      {r.description}
                    </p>
                  ),
                },
              ),
            )}
          {hr &&
            button("Assign recruiter", {
              path: path + "/manage",
              item: { action: "assign", recruiter: r.recruiter },
              fields: [["recruiter", d!.reviewers || []]],
            })}
          {hr &&
            button("Hiring cost", {
              path: path + "/manage",
              item: { action: "cost", cost: r.hiring_cost },
              fields: [["cost", "number"]],
              body: (
                <p>
                  Total recruitment spend in{" "}
                  {r.currency || d!.settings.currency}
                </p>
              ),
            })}
        </>
      );
    if (p === "reviews" && !r.rating && lead && r.employee !== me.id)
      return button("Review", {
        path,
        patch: true,
        fields: ["feedback", ["rating", ["1", "2", "3", "4", "5"]]],
      });
    if (p === "payroll")
      return button("Payslip", {
        title: "Payslip · " + r.period,
        body: (
          <>
            <p>{r.name} · Simulation</p>
            {["basic", "allowances", "deductions", "net"].map((k) => (
              <div key={k} className="row line">
                {label(k)}
                <b>{money(r[k])}</b>
              </div>
            ))}
            <button type="button" onClick={() => window.print()}>
              <Printer /> Print / Save PDF
            </button>
          </>
        ),
      });
    if (["applications", "interviews"].includes(p)) {
      const stages = [
        "Applied",
        "Under Review",
        "Shortlisted",
        "Interview",
        "Selected",
        "Offer Accepted",
        "Onboarding",
      ];
      const i = stages.indexOf(r.stage);
      const file = (
        <button className="text" onClick={() => inspect(r.id)}>
          Hiring file
        </button>
      );
      if (i === 6 && hr)
        return (
          <>
            {file}
            <button className="text" onClick={() => go("joining")}>
              Open onboarding
            </button>
          </>
        );
      const move = (stage: string, title = stage) =>
        button(title, {
          path: "applications/" + r.id + "/status",
          patch: true,
          item: { stage },
          fields:
            stage === "Interview"
              ? ["label", "panel", ["interview", "datetime-local"]]
              : [],
        });
      return (
        <>
          {file}
          {i >= 0 && (
            <>
              {i < 6 &&
                !(i === 4 && (r.portal || !hr)) &&
                move(stages[i + 1], "Move to " + stages[i + 1])}
              {i === 3 && move("Interview", "Add round")}
              {move("Rejected", "Reject")}
            </>
          )}
        </>
      );
    }
  }
  function cell(k: string, v: any, r: Row) {
    if (k === "policy_date") return v || "Default";
    if (k === "days" && v != null) return Number(v);
    if (k === "review_stage" && r.delegate_id)
      return "Delegated until " + r.delegated_until;
    if (v == null) return "—";
    if (k === "department" && page === "employees")
      return (
        <>
          {v}
          <small>{r.employment_type}</small>
        </>
      );
    if (k === "name" && page === "employees")
      return (
        <button className="person profileLink" onClick={() => profile(r)}>
          <Avatar name={v} />
          <span>
            {v} {d?.pendingProfiles?.includes(r.id) && <sup>Review</sup>}
            <small>
              {r.employee_code} · {r.title}
            </small>
          </span>
        </button>
      );
    if (k === "name" && r.id)
      return (
        <span className="person">
          <Avatar name={v} />
          <span>
            {v}
            {page === "employees" && (
              <small>
                {r.email} · EMP-{r.id}
              </small>
            )}
          </span>
        </span>
      );
    if (["active", "stage", "status"].includes(k)) {
      let s = k === "active" ? (v ? "Active" : "Inactive") : v;
      return <span className={"tag " + s.split(" ")[0]}>{s}</span>;
    }
    if (["starts", "ends", "work_day", "joined", "due"].includes(k))
      return date(v);
    if (["arrival", "departure"].includes(k)) return time(v);
    if (["interview", "created"].includes(k))
      return formatInstant(v, zone, locale);
    return page === "payroll" ? money(v) : v;
  }
  function table(p: string, rows: Row[], cols = pages[p][2].split(" ")) {
    return (
      <div className="scroll">
        <table>
          <thead>
            <tr>
              {cols.map((k) => (
                <th key={k}>
                  <button
                    onClick={() => {
                      if (page === "home") go(p);
                      order(sort === k ? "-" + k : k);
                      skip(0);
                    }}
                  >
                    {label(k)}
                    {sort === k ? " ↑" : sort === "-" + k ? " ↓" : ""}
                  </button>
                </th>
              ))}
              <th>Actions</th>
            </tr>
          </thead>
          <tbody>
            {rows.map((r) => (
              <tr key={r.id || r.name + r.work_day + r.employee}>
                {cols.map((k) => (
                  <td key={k}>{cell(k, r[k], r)}</td>
                ))}
                <td>
                  <div className="actions">{actions(p, r)}</div>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
        {!rows.length && <p className="empty">No matching records</p>}
      </div>
    );
  }
  const currentApplicant = d.applications?.find((r) => r.id === applicant);
  const raw = data[page] || [],
    key = ["status", "stage", "department", "period", "work_day"].find(
      (k) => raw[0]?.[k] != null,
    );
  const rows = raw.filter(
    (r) =>
      (page !== "employees" ||
        !status ||
        (status === "Review"
          ? d.pendingProfiles?.includes(r.id)
          : status === "Active"
            ? r.active
            : status === "Inactive"
              ? !r.active
              : r.employment_type === status)) &&
      (!key || !filter || String(r[key]) === filter) &&
      Object.values(r).join(" ").toLowerCase().includes(query.toLowerCase()),
  );
  if (sort) {
    let k = sort.replace("-", "");
    rows.sort(
      (a, b) =>
        String(a[k]).localeCompare(String(b[k]), "en", { numeric: true }) *
        (sort[0] === "-" ? -1 : 1),
    );
  }
  function download(p: string, list: Row[]) {
    const cols =
      p === "employees"
        ? [
            "employee_code",
            "name",
            "email",
            "department",
            "title",
            "joined",
            "manager",
            "employment_type",
            "office",
            "active",
          ]
        : pages[p][2].split(" ");
    const csv = [cols.map(label), ...list.map((r) => cols.map((c) => r[c]))]
      .map((row) =>
        row
          .map(
            (v) =>
              '"' +
              String(v ?? "")
                .replace(/^([\s]*[=+@-])/, "'$1")
                .replaceAll('"', '""') +
              '"',
          )
          .join(","),
      )
      .join("\r\n");
    const a = document.createElement("a");
    a.href = URL.createObjectURL(
      new Blob(["\uFEFF" + csv], { type: "text/csv" }),
    );
    a.download = p + "-" + today + ".csv";
    a.click();
    setTimeout(() => URL.revokeObjectURL(a.href), 5000);
  }
  const days = Array.from({ length: week }, (_, i) => {
    const day = new Date(Date.parse(today) - (week - i - 1) * 86400000)
      .toISOString()
      .slice(0, 10);
    const records = attendance.filter((a) => a.work_day === day);
    const late = records.filter((a) =>
      a.late_min != null ? a.late_min > 0 : time(a.arrival) > "09:30",
    ).length;
    return { day, late, on: records.length - late };
  });
  const colors = [
    "#2563eb",
    "#52b9cf",
    "#f7bc68",
    "#8797ed",
    "#ed9283",
    "#aac9cc",
  ];
  const depts = data.departments
    .filter((t) => t.members)
    .sort((a, b) => b.members - a.members);
  let acc = 0;
  const segments = depts.map((t, i) => {
    let start = acc;
    acc += (100 * t.members) / active.length;
    return colors[i % 6] + " " + start + "% " + acc + "%";
  });
  const metrics: [string, string, number, LucideIcon, string][] = [
    [
      "employees",
      lead ? "Total employees" : "My profile",
      active.length,
      Users,
      lead
        ? active.filter((e) => e.joined.startsWith(today.slice(0, 7))).length +
          " joined this month"
        : me.title,
    ],
    [
      "attendance",
      "Present today",
      present.length,
      UserCheck,
      Math.round((present.length * 100) / active.length) + "% attendance",
    ],
    ...(hiring
      ? [
          [
            "jobs",
            "Open positions",
            jobs.length,
            BriefcaseBusiness,
            d.applications!.length + " applications",
          ] as [string, string, number, LucideIcon, string],
        ]
      : []),
    [
      "leaves",
      "Pending leave",
      pending.length,
      CalendarClock,
      "Awaiting approval",
    ],
  ];
  const more = (p: string) => (
    <button className="text" onClick={() => go(p)}>
      View all <ArrowRight size={15} />
    </button>
  );
  const dashboard = (
    <>
      <section className="hero">
        <Landscape />
        <div>
          <span>
            <CalendarDays size={15} />
            {date(today, {
              weekday: "long",
              day: "numeric",
              month: "long",
              year: "numeric",
            })}
          </span>
          <h1>Welcome back, {me.name.split(" ")[0]}!</h1>
          <p>
            Here’s what’s happening{" "}
            {lead ? "across your team" : "in your workspace"} today.
          </p>
        </div>
      </section>
      <div className="metrics">
        {metrics.map(([p, title, n, Icon, desc], i) => (
          <button key={p} onClick={() => go(p)}>
            <span className={"tile c" + i}>
              <Icon />
            </span>
            <span>
              {title}
              <strong>{n}</strong>
              <small>{desc}</small>
            </span>
            <ArrowUpRight size={16} />
          </button>
        ))}
      </div>
      <div className="grid">
        <section>
          <div className="row">
            <h2>Attendance overview</h2>
            <select
              aria-label="Attendance range"
              value={week}
              onChange={(e) => range(+e.target.value)}
            >
              {[7, 14, 30].map((n) => (
                <option key={n} value={n}>
                  Last {n} days
                </option>
              ))}
            </select>
          </div>
          <div className="legend">
            <i />
            On time
            <i />
            Late
          </div>
          <div className="chart">
            {[4, 3, 2, 1, 0].map((n) => (
              <div key={n} className="axis">
                {n *
                  Math.ceil(
                    Math.max(active.length, ...days.map((x) => x.on + x.late)) /
                      4,
                  )}
                <hr />
              </div>
            ))}
            <div className="bars">
              {days.map(({ day, on, late }, i) => {
                const max =
                  4 *
                  Math.ceil(
                    Math.max(active.length, ...days.map((x) => x.on + x.late)) /
                      4,
                  );
                return (
                  <button
                    key={day}
                    title={
                      date(day) + " · " + on + " on time, " + late + " late"
                    }
                    onClick={() => {
                      go("attendance");
                      select(day);
                    }}
                  >
                    <em style={{ height: (late / max) * 100 + "%" }} />
                    <em style={{ height: (on / max) * 100 + "%" }} />
                    <small>
                      {week === 7
                        ? date(day, { weekday: "short" })
                        : week === 14 || i % 5 === 0
                          ? +day.slice(-2)
                          : ""}
                    </small>
                  </button>
                );
              })}
            </div>
          </div>
        </section>
        <section>
          <div className="row">
            <h2>Employees by department</h2>
            <button
              className="icon"
              aria-label="Departments"
              onClick={() => go("departments")}
            >
              <ArrowUpRight size={18} />
            </button>
          </div>
          <div className="distribution">
            <div
              className="donut"
              style={{
                background: "conic-gradient(" + segments.join(",") + ")",
              }}
            >
              <div>
                <strong>{active.length}</strong>
                <small>Total</small>
              </div>
            </div>
            <div>
              {depts.map((t, i) => (
                <button
                  key={t.name}
                  onClick={() => {
                    go("employees");
                    select(t.name);
                  }}
                >
                  <i style={{ background: colors[i % 6] }} />
                  {t.name}
                  <b>{t.members}</b>
                </button>
              ))}
            </div>
          </div>
        </section>
        <section className="requests">
          <div className="row">
            <h2>
              Leave requests{" "}
              <sup aria-label={pending.length + " pending"}>
                {pending.length}
              </sup>
            </h2>
            {more("leaves")}
          </div>
          {table("leaves", pending.slice(0, 4), [
            "name",
            "kind",
            "starts",
            "days",
          ])}
        </section>
        {hiring && (
          <section>
            <div className="row">
              <h2>Interview schedule · IST</h2>
              {more("interviews")}
            </div>
            {interviews
              .filter((c) => c.interview.slice(0, 10) >= today)
              .slice(0, 5)
              .map((c) => (
                <button
                  className="meeting"
                  key={c.id}
                  onClick={() => go("interviews", c.name)}
                >
                  <Avatar name={c.name} />
                  <span>
                    {c.name}
                    <small>{c.title}</small>
                  </span>
                  <span>
                    {time(c.interview)}
                    <small>
                      {c.interview.startsWith(today)
                        ? "Today"
                        : date(c.interview)}
                    </small>
                  </span>
                </button>
              ))}
            {!interviews.some((c) => c.interview.slice(0, 10) >= today) && (
              <p>No interviews scheduled</p>
            )}
          </section>
        )}
      </div>
    </>
  );
  const [title] = pages[page];
  const drop = (k: string) => toggle(menu === k ? "" : k);
  return (
    <div className={"app " + (small ? "small" : "")}>
      {menu && <div className="back" onClick={() => toggle("")} />}
      <button className="skipContent" onClick={focusContent}>
        Skip to content
      </button>
      <aside id="workspace-navigation">
        <Logo />
        {shared && (
          <select
            className="company"
            aria-label="Active company"
            value={d.company}
            onChange={async (e) => {
              const company = e.target.value;
              if (!company || busy) return;
              wait(true);
              try {
                await api("sessions/switch", { company });
                channel?.postMessage("switched");
                location.reload();
              } catch (e: any) {
                toast(e.message);
                wait(false);
              }
            }}
          >
            {companies.map((c) => (
              <option key={c.id} value={c.id}>
                {c.name}
              </option>
            ))}
          </select>
        )}
        <nav aria-label="Workspace">
          {links.map((p, i) => {
            const [t, I, , group] = pages[p];
            return (
              <div key={p}>
                {pages[links[i - 1]]?.[3] !== group && <h4>{group}</h4>}
                <button
                  title={t}
                  aria-label={
                    !mobile && small
                      ? p === "leaves" && pending.length
                        ? t + " " + pending.length + " pending"
                        : t
                      : undefined
                  }
                  aria-current={page === p ? "page" : undefined}
                  className={page === p ? "selected" : ""}
                  onClick={() => go(p)}
                >
                  <I />
                  <span>{t}</span>
                  {p === "leaves" && pending.length > 0 && (
                    <sup aria-label={pending.length + " pending"}>
                      {pending.length}
                    </sup>
                  )}
                </button>
              </div>
            );
          })}
        </nav>
        <button
          className="account"
          onClick={() =>
            open({
              title: me.name,
              body: (
                <>
                  <p>{me.email}</p>
                  <button
                    type="button"
                    onClick={() => profile(byId.get(me.id)!)}
                  >
                    My employee profile
                  </button>
                  {shared && (
                    <>
                      {d.authenticator ? (
                        <small>Authenticator enabled</small>
                      ) : (
                        <button
                          type="button"
                          onClick={() =>
                            open({
                              title: "Enable authenticator",
                              body: (
                                <p>
                                  Enter your password to begin. Once enabled,
                                  sign-in and password reset will also require
                                  an authenticator code.
                                </p>
                              ),
                              fields: [["password", "password"]],
                              path: "auth/authenticator",
                              submit: "Continue",
                            })
                          }
                        >
                          Enable authenticator
                        </button>
                      )}
                      <button
                        type="button"
                        onClick={async () => {
                          try {
                            const entries: Row[] = await api("auth/history");
                            open({
                              title: "Security history",
                              body: (
                                <>
                                  {entries.map((entry, i) => (
                                    <div key={i}>
                                      {entry.action.replaceAll("_", " ")}
                                      <small>
                                        {formatInstant(
                                          entry.created,
                                          zone,
                                          locale,
                                        )}
                                      </small>
                                    </div>
                                  ))}
                                </>
                              ),
                            });
                          } catch (e: any) {
                            fail(e.message);
                          }
                        }}
                      >
                        Security history
                      </button>
                      <button
                        type="button"
                        onClick={async () => {
                          try {
                            const sessions = await api("sessions");
                            open({
                              title: "Active sessions",
                              body: (
                                <>
                                  {sessions.map((device: Row) => (
                                    <div className="device" key={device.id}>
                                      <b>
                                        {device.current_session
                                          ? "This browser"
                                          : "Other session"}
                                      </b>
                                      <small>{device.device}</small>
                                      <small>
                                        Started{" "}
                                        {formatInstant(
                                          device.created,
                                          zone,
                                          locale,
                                        )}
                                      </small>
                                    </div>
                                  ))}
                                  <button
                                    type="button"
                                    className="text"
                                    onClick={async () => {
                                      try {
                                        await api("auth/logout-all", {});
                                        channel?.postMessage("signed-out");
                                        location.reload();
                                      } catch (e: any) {
                                        fail(e.message);
                                      }
                                    }}
                                  >
                                    Sign out everywhere
                                  </button>
                                </>
                              ),
                            });
                          } catch (e: any) {
                            fail(e.message);
                          }
                        }}
                      >
                        Manage sessions
                      </button>
                    </>
                  )}
                  <label>
                    Regional format
                    <select
                      defaultValue={locale}
                      onChange={(e) => {
                        localStorage.setItem("pc-locale", e.target.value);
                        location.reload();
                      }}
                    >
                      {["en-IN", "en-GB", "en-US", "hi-IN"].map((l) => (
                        <option key={l}>{l}</option>
                      ))}
                    </select>
                  </label>
                  <label>
                    Interview and audit table time zone
                    <select
                      defaultValue={zone}
                      onChange={(e) => {
                        localStorage.setItem("pc-zone", e.target.value);
                        location.reload();
                      }}
                    >
                      {[
                        "Asia/Kolkata",
                        "UTC",
                        "America/New_York",
                        "Europe/London",
                      ].map((z) => (
                        <option key={z}>{z}</option>
                      ))}
                    </select>
                  </label>
                  <p>
                    {me.title} · {me.department}
                  </p>
                  <button
                    type="button"
                    onClick={() =>
                      open({
                        title: "Change password",
                        path: "password",
                        fields: [
                          ["current", "password"],
                          ["password", "password"],
                        ],
                      })
                    }
                  >
                    Change password
                  </button>
                  <button
                    type="button"
                    onClick={async () => {
                      try {
                        await api("auth/logout", {});
                      } catch (e: any) {
                        fail(e.message);
                        return;
                      }
                      channel?.postMessage("signed-out");
                      sessionStorage.signedOut = "1";
                      location.reload();
                    }}
                  >
                    <LogOut />
                    Sign out
                  </button>
                </>
              ),
            })
          }
        >
          <Avatar name={me.name} />
          <span>
            {me.name}
            <small>{me.access_role.replace("ADMIN", "Administrator")}</small>
          </span>
          <ChevronRight size={16} />
        </button>
      </aside>
      <main>
        <header>
          <button
            className="icon"
            id="navigation-toggle"
            aria-controls="workspace-navigation"
            aria-expanded={mobile ? small : !small}
            aria-label="Toggle navigation"
            onClick={() => collapse(!small)}
          >
            <PanelLeft />
          </button>
          <b>{title}</b>
          <button
            aria-label="Search workspace"
            className="search"
            onClick={() => drop("search")}
          >
            <Search /> <span>Search workspace</span>
          </button>
          <ThemeSwitch />
          <button
            className="icon bell"
            aria-label="Notifications"
            onClick={() => drop("bell")}
          >
            <Bell />
            {(unread > 0 || pending.length > 0) && <i />}
          </button>
          <button className="primary" onClick={() => drop("new")}>
            <Plus />
            Quick add
            <ChevronDown size={15} />
          </button>
          {menu && (
            <div className="popup">
              {menu === "new" ? (
                Object.values(create).map((m) => (
                  <button key={m.path} onClick={() => open(m)}>
                    {m.title}
                  </button>
                ))
              ) : menu === "bell" ? (
                <>
                  <b>Notifications</b>
                  <button
                    onClick={() => {
                      go("approvals");
                      startInbox("Notifications");
                    }}
                  >
                    {unread} unread notifications
                  </button>
                  <button onClick={() => go("leaves")}>
                    {pending.length} pending leave requests
                  </button>
                  {hiring && (
                    <button onClick={() => go("interviews")}>
                      {interviews.length} scheduled interviews
                    </button>
                  )}
                </>
              ) : (
                <form
                  onSubmit={(e) => {
                    e.preventDefault();
                    const f = new FormData(e.currentTarget);
                    go(String(f.get("section")), String(f.get("term")));
                  }}
                >
                  <select aria-label="Search section" name="section">
                    {links
                      .filter((p) => data[p])
                      .map((p) => (
                        <option value={p} key={p}>
                          {pages[p][0]}
                        </option>
                      ))}
                  </select>
                  <input
                    aria-label="Search records"
                    autoFocus
                    name="term"
                    placeholder="Search records"
                  />
                  <button className="primary">Search</button>
                </form>
              )}
            </div>
          )}
        </header>
        <article id="workspace-content" aria-label={title} tabIndex={-1}>
          {page === "home" ? (
            dashboard
          ) : ["self-service", "team", "helpdesk", "community"].includes(
              page,
            ) ? (
            <Portal
              key={String(d.company) + me.id + page}
              base={page}
              me={me}
              api={api}
              go={go}
              profile={() => profile(byId.get(me.id)!)}
            />
          ) : ["benefits", "planning", "exits"].includes(page) ? (
            <Lifecycle
              key={String(d.company) + me.id + page}
              base={page}
              api={api}
              d={d}
              go={go}
            />
          ) : ["expenses", "projects", "assets"].includes(page) ? (
            <Operations
              key={String(d.company) + me.id + page}
              base={page}
              d={d}
              api={api}
            />
          ) : page === "learning" ? (
            <Learning
              d={d}
              api={api}
              open={open}
              key={String(d.company) + me.id}
            />
          ) : page === "attendance" ? (
            <Attendance
              key={String(d.company) + me.id}
              d={d}
              api={api}
              refresh={refresh}
            />
          ) : page === "documents" ? (
            <Documents key={String(d.company) + me.id} api={api} d={d} />
          ) : page === "joining" ? (
            <Joining
              key={String(d.company) + me.id}
              shared={shared}
              go={go}
              refresh={refresh}
              d={d}
              api={api}
            />
          ) : page === "tests" && hiring ? (
            <Assessments d={d} api={api} refresh={refresh} />
          ) : page === "opportunities" ? (
            <OpportunityList d={d} api={api} />
          ) : page === "hiringReport" && hiring && !currentApplicant ? (
            <HiringReport d={d} api={api} refresh={refresh} inspect={inspect} />
          ) : currentApplicant && hiring ? (
            <FileView
              key={currentApplicant.id}
              d={d}
              r={currentApplicant}
              api={api}
              back={() => inspect(undefined)}
              refresh={refresh}
            />
          ) : page === "approvals" ? (
            <Approvals
              key={String(d.company) + me.id + inboxTab}
              me={me}
              api={api}
              locale={locale}
              zone={zone}
              onCount={count}
              start={inboxTab}
            />
          ) : page === "organization" ? (
            <Organization
              settings={d.settings}
              items={d.catalog}
              active={active}
              open={open}
              admin={admin}
              profile={profile}
            />
          ) : page === "integrations" && admin ? (
            <Integrations key={String(d.company) + me.id} api={api} />
          ) : page === "drafts" && hiring ? (
            <Drafts key={String(d.company) + me.id} />
          ) : page === "subscription" ? (
            <Subscription
              key={String(d.company) + me.id + me.access_role}
              d={d}
              api={api}
            />
          ) : page === "reports" ? (
            <>
              <h1>Reports</h1>
              {hr && (
                <Analytics
                  key={String(d.company) + me.id + me.access_role}
                  api={api}
                  open={open}
                  departments={departments}
                />
              )}
              <section>
                <h2>Workspace downloads</h2>
                {links
                  .filter((k) => data[k])
                  .map((k) => (
                    <div key={k} className="row line">
                      {pages[k][0]}
                      <button onClick={() => download(k, data[k])}>
                        <Download />
                        Export CSV
                      </button>
                    </div>
                  ))}
              </section>
            </>
          ) : (
            <>
              <div className="row heading">
                <h1>{title}</h1>
                {page === "employees" && hr && (
                  <button
                    className="text importBtn"
                    onClick={() =>
                      open({
                        title: "Import employees",
                        path: "employees/import",
                        submit: "Import employees",
                        body: <ImportFields shared={shared} />,
                      })
                    }
                  >
                    <FileUp />
                    Import CSV
                  </button>
                )}
                {page === "jobs" && (
                  <a
                    href={
                      shared
                        ? "/?company=" + encodeURIComponent(slug) + "#careers"
                        : "/#careers"
                    }
                    target="_blank"
                  >
                    Public careers ↗
                  </a>
                )}
                {create[page] && (
                  <button
                    className="primary"
                    onClick={() => open(create[page])}
                  >
                    <Plus />
                    {create[page].title}
                  </button>
                )}
              </div>
              {page === "payroll" &&
                (hr ? (
                  <Payroll key={String(d.company) + me.id} api={api} d={d} />
                ) : (
                  <p>
                    Simulated payroll · INR · No statutory deductions calculated
                  </p>
                ))}
              {page === "reviews" && (
                <Performance d={d} api={api} key={String(d.company) + me.id} />
              )}
              {page === "leaves" && (
                <LeavePanel
                  key={String(d.company) + me.id}
                  d={d}
                  api={api}
                  open={open}
                  staff={hr}
                />
              )}
              <section className={"list " + page}>
                <div className="tools">
                  <input
                    aria-label={"Search " + title.toLowerCase()}
                    placeholder={"Search " + title.toLowerCase()}
                    value={query}
                    onChange={(e) => {
                      search(e.target.value);
                      skip(0);
                    }}
                  />
                  {key && (
                    <select
                      aria-label="Filter"
                      value={filter}
                      onChange={(e) => {
                        select(e.target.value);
                        skip(0);
                      }}
                    >
                      <option value="">All · {label(key)}</option>
                      {Array.from(new Set(raw.map((r) => r[key]))).map((x) => (
                        <option key={x}>{x}</option>
                      ))}
                    </select>
                  )}
                  {page === "employees" && (
                    <select
                      aria-label="Employment filter"
                      value={status}
                      onChange={(e) => {
                        statusFilter(e.target.value);
                        skip(0);
                      }}
                    >
                      <option value="">All employment</option>
                      {[
                        "Active",
                        "Inactive",
                        "Permanent",
                        "Temporary",
                        "Contract",
                        "Intern",
                        ...(hr ? ["Review"] : []),
                      ].map((k) => (
                        <option key={k}>{k}</option>
                      ))}
                    </select>
                  )}
                  <button onClick={() => download(page, rows)}>
                    <Download />
                    Export
                  </button>
                </div>
                {table(page, rows.slice(offset, offset + 12))}
                <div className="tools">
                  <span>
                    {rows.length ? offset + 1 : 0}–
                    {Math.min(offset + 12, rows.length)} of {rows.length}
                  </span>
                  <button disabled={!offset} onClick={() => skip(offset - 12)}>
                    Previous
                  </button>
                  <button
                    disabled={offset + 12 >= rows.length}
                    onClick={() => skip(offset + 12)}
                  >
                    Next
                  </button>
                </div>
              </section>
            </>
          )}
        </article>
      </main>
      {overlay}
    </div>
  );
}
createRoot(document.getElementById("root")!).render(<App />);
