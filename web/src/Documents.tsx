import { useEffect, useState, type FormEvent } from "react";
import {
  FileText,
  FolderLock,
  Upload,
  Download,
  History,
  Plus,
  X,
} from "lucide-react";
type Row = Record<string, any>;
type Api = (path: string, body?: Row) => Promise<any>;
const types = [
  "Personal",
  "Policy",
  "Contract",
  "Offer letter",
  "Experience letter",
  "Relieving letter",
  "Salary certificate",
  "Appointment letter",
  "Template",
];
export function FileInput() {
  return (
    <label>
      Document
      <input name="file" type="file" required accept=".pdf,.docx,.txt" />
      <small>
        PDF, DOCX or TXT · 5 MB maximum. Uploads stay quarantined until a
        malware scan succeeds.
      </small>
    </label>
  );
}
export function Documents({ api, d }: { api: Api; d: Row }) {
  const hr = ["ADMIN", "HR"].includes(d.me.access_role);
  const [rows, set] = useState<Row[]>([]),
    [revision, revise] = useState<Row>(),
    [form, mode] = useState(""),
    [kind, type] = useState("Personal"),
    [error, fail] = useState(""),
    [info, notice] = useState(""),
    [filter, select] = useState("Library"),
    [busy, wait] = useState(false),
    [query, search] = useState(""),
    [events, show] = useState<Row[]>([]),
    [body, write] = useState("");
  const load = () => api("documents").then(set);
  useEffect(() => {
    load().catch((e) => fail(e.message));
  }, []);
  function edit(action: string, r?: Row) {
    mode(action);
    type(
      r?.category || (action === "Compose" ? "Appointment letter" : "Personal"),
    );
    revise(r);
    notice("");
    fail("");
    write("");
  }
  async function run(work: () => Promise<void>) {
    if (busy) return;
    wait(true);
    fail("");
    notice("");
    try {
      await work();
    } catch (e: any) {
      fail(e.message);
    } finally {
      wait(false);
    }
  }
  function decision(row: Row, action: string) {
    run(async () => {
      const result = await api("documents/" + row.id + "/" + action, {});
      if (action === "download") {
        const url = URL.createObjectURL(result);
        const a = document.createElement("a");
        a.href = url;
        a.download = "document-" + row.id + "." + row.extension;
        a.click();
        setTimeout(() => URL.revokeObjectURL(url), 30000);
      } else {
        await load();
        notice("Document status refreshed.");
      }
    });
  }
  function submit(e: FormEvent<HTMLFormElement>) {
    e.preventDefault();
    const input = new FormData(e.currentTarget);
    run(async () => {
      const data: Row = {
        title: input.get("title"),
        category: kind,
        employee: general
          ? null
          : revision?.employee || Number(input.get("employee")) || d.me.id,
        previous: revision?.id,
      };
      if (form === "Compose") await api("documents/letters", { ...data, body });
      else {
        const file = input.get("file") as File;
        if (file.size > 5242880) throw Error("Choose a file up to 5 MB.");
        const payload = new FormData();
        payload.append(
          "metadata",
          new Blob(
            [
              JSON.stringify({
                ...data,
                expires: input.get("expires") || null,
                retain_until: input.get("retain_until") || null,
              }),
            ],
            { type: "application/json" },
          ),
        );
        payload.append("file", file);
        await api("documents", payload);
      }
      await load();
      edit("");
      select("Library");
      search("");
      notice("Document recorded. Check its status below.");
    });
  }
  const general = ["Template", "Policy"].includes(kind);
  const owners = new Map<number, string>(
    d.employees.map((r: Row) => [r.id, r.name] as [number, string]),
  );
  const visible = rows.filter(
    (r) =>
      (filter === "Library" ||
        (filter === "Policies" && r.category === "Policy") ||
        (filter === "Needs attention" &&
          ["Quarantined", "Review", "Blocked"].includes(r.state)) ||
        (filter === "My files" && r.employee === d.me.id)) &&
      [r.title, r.category, owners.get(r.employee), r.state]
        .join(" ")
        .toLowerCase()
        .includes(query.toLowerCase()),
  );
  return (
    <div className="workforce docs">
      <div className="row">
        <div>
          <h1>Documents</h1>
          <p>Private files, company policies and employment letters.</p>
        </div>
        {!form && (
          <div className="flowActions">
            {hr && (
              <button className="text" onClick={() => edit("Compose")}>
                <Plus />
                Create letter
              </button>
            )}
            <button className="primary" onClick={() => edit("Upload")}>
              <Upload />
              Upload document
            </button>
          </div>
        )}
      </div>
      {error && <p role="alert">{error}</p>}
      {info && <p role="status">{info}</p>}
      {form ? (
        <section className="flowPanel">
          <div className="row">
            <h2>
              {form === "History"
                ? revision?.title
                : form === "Compose"
                  ? "Create letter"
                  : "Upload document"}
            </h2>
            <button aria-label="Close panel" onClick={() => edit("")}>
              <X />
            </button>
          </div>
          {form === "History" ? (
            events.map((r, i) => (
              <div key={i} className="flowItem">
                <History />
                <div>
                  <b>{r.action_name}</b>
                  <small>
                    {new Date(r.created).toLocaleString()} ·{" "}
                    {r.actor
                      ? owners.get(r.actor) || "Staff #" + r.actor
                      : "Candidate"}
                  </small>
                </div>
              </div>
            ))
          ) : (
            <form className="flowStack" onSubmit={submit}>
              <label>
                Title
                <input
                  required
                  maxLength={120}
                  name="title"
                  defaultValue={revision?.title}
                />
              </label>
              <label>
                Category
                <select
                  value={kind}
                  disabled={!!revision}
                  onChange={(e) => type(e.target.value)}
                >
                  {(hr
                    ? types.filter(
                        (k) => form !== "Compose" || k !== "Personal",
                      )
                    : ["Personal"]
                  ).map((k) => (
                    <option key={k}>{k}</option>
                  ))}
                </select>
              </label>
              {hr && !general && (
                <label>
                  Employee
                  <select
                    required
                    name="employee"
                    defaultValue={revision?.employee || ""}
                    disabled={!!revision}
                  >
                    <option value="" disabled>
                      Choose employee
                    </option>
                    {d.employees.map((r: Row) => (
                      <option key={r.id} value={r.id}>
                        {r.name} · #{r.id}
                      </option>
                    ))}
                  </select>
                </label>
              )}
              {form === "Compose" ? (
                <>
                  {kind !== "Template" && (
                    <label>
                      Start from an approved template
                      <select
                        defaultValue=""
                        onChange={(e) => {
                          const id = e.target.value;
                          if (id)
                            run(async () =>
                              write(
                                await (
                                  await api("documents/" + id + "/download", {})
                                ).text(),
                              ),
                            );
                        }}
                      >
                        <option value="">Blank letter</option>
                        {rows
                          .filter(
                            (r) =>
                              r.category === "Template" &&
                              r.extension === "txt" &&
                              r.state === "Approved",
                          )
                          .map((r) => (
                            <option key={r.id} value={r.id}>
                              {r.title} · v{r.revision}
                            </option>
                          ))}
                      </select>
                    </label>
                  )}
                  <label>
                    Letter text
                    <textarea
                      rows={9}
                      required
                      maxLength={6000}
                      value={body}
                      onChange={(e) => write(e.target.value)}
                    />
                  </label>
                  <small>
                    {
                      "Use {{name}}, {{title}} and {{department}} for employee details. Another HR reviewer must approve."
                    }
                  </small>
                </>
              ) : (
                <>
                  <FileInput />
                  <label>
                    Expiry date (optional)
                    <input name="expires" type="date" />
                  </label>
                  {hr && (
                    <label>
                      Retain until (optional)
                      <input name="retain_until" type="date" />
                    </label>
                  )}
                </>
              )}
              <button className="primary" disabled={busy}>
                {form === "Compose"
                  ? "Submit for review"
                  : revision
                    ? "Upload revision"
                    : "Upload file"}
              </button>
            </form>
          )}
        </section>
      ) : (
        <section>
          <div className="row">
            <div className="tabs">
              {["Library", "My files", "Policies", "Needs attention"].map(
                (t) => (
                  <button
                    key={t}
                    aria-pressed={filter === t}
                    onClick={() => select(t)}
                  >
                    {t}
                  </button>
                ),
              )}
            </div>
            <input
              type="search"
              aria-label="Search documents"
              placeholder="Search documents"
              value={query}
              onChange={(e) => search(e.target.value)}
            />
          </div>
          {!visible.length && (
            <div className="blank">
              <FolderLock />
              <b>No documents to display</b>
              <p>Upload a document or change your filters.</p>
            </div>
          )}
          {visible.map((r) => (
            <div key={r.id} className="flowItem">
              <FileText />
              <div>
                <b>{r.title}</b> <sup>v{r.revision}</sup>
                <small>
                  {r.category} ·{" "}
                  {r.employee
                    ? owners.get(r.employee)
                    : r.applicant
                      ? "Applicant #" + r.applicant
                      : "Company"}{" "}
                  · {r.extension.toUpperCase()}
                  {r.expires ? " · Expires " + r.expires : ""}
                </small>
              </div>
              <b>{r.state}</b>
              <span className="flowActions">
                {(r.state === "Approved" || (hr && r.state === "Review")) && (
                  <button
                    disabled={busy}
                    className="text"
                    onClick={() => decision(r, "download")}
                  >
                    <Download />
                    Download
                  </button>
                )}
                {hr && r.state === "Quarantined" && (
                  <button
                    disabled={busy}
                    className="text"
                    onClick={() => decision(r, "rescan")}
                  >
                    Retry scan
                  </button>
                )}
                {hr &&
                  r.state === "Review" &&
                  r.author !== d.me.id &&
                  r.employee !== d.me.id &&
                  ["Approve", "Reject"].map((action) => (
                    <button
                      key={action}
                      disabled={busy}
                      className="text"
                      onClick={() => decision(r, action.toLowerCase())}
                    >
                      {action}
                    </button>
                  ))}
                {!r.applicant &&
                  (hr || r.category === "Personal") &&
                  r.state !== "Archived" &&
                  !rows.some(
                    (x) => x.family === r.family && x.revision > r.revision,
                  ) && (
                    <button className="text" onClick={() => edit("Upload", r)}>
                      New version
                    </button>
                  )}
                {hr &&
                  !r.applicant &&
                  ["Approved", "Rejected", "Blocked"].includes(r.state) && (
                    <button
                      onClick={() => {
                        if (
                          confirm(
                            "Archive this version and disable its download?",
                          )
                        )
                          decision(r, "archive");
                      }}
                    >
                      Archive
                    </button>
                  )}
                {(hr || r.employee === d.me.id) && (
                  <button
                    aria-label={"History for " + r.title}
                    title="History"
                    onClick={() =>
                      run(async () => {
                        show(await api("documents/" + r.id + "/history"));
                        edit("History", r);
                      })
                    }
                  >
                    <History />
                  </button>
                )}
              </span>
            </div>
          ))}
        </section>
      )}
    </div>
  );
}
