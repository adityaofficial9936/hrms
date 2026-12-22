# Performance and learning · Phase 10

Use synthetic accounts during evaluation. Existing standalone goals remain under Performance, with their original department review permissions. They are separate from scored cycles.

## Performance

1. As HR or admin open **Performance → Cycles**. Choose explicit inclusive dates in the company zone, a frequency label, a maximum rating from 2 to 10 and integer weights. The manager receives the balance of 100 percent. Zero self or peer weight skips that role. The frequency label does not schedule a recurring job.
2. Assign each employee once. Select a different active department manager or an HR or admin evaluator. If peer feedback is weighted, select a third active person. Plan for an independent HR or admin publisher outside each assignment. The system does not automatically replace transferred or disabled reviewers.
3. The employee and assigned lead can add goals, KPIs and OKRs with positive integer targets and update progress during the open dates. A lead can copy a team objective to their active assignments in the selected subject's department and cycle. Each copy tracks its own progress. A frozen or conflicting copy blocks the batch.
4. The assigned participants submit once per role. The first submission freezes objectives. Reviewers see their own raw evaluations. Independent HR and admin coordinators see all evaluations for calibration. Employees receive only their own feedback and the published summary. An assigned peer cannot retrieve the published result. Only coordinators see the cycle directory. Managers must still have the correct role and department when acting.
5. HR or admin closes a cycle after all evaluations arrive. After the deadline, incomplete cycles may be closed but incomplete appraisals cannot be published. Closing is permanent. A separate HR or admin reviewer can publish the weighted score or a calibrated value within the scale with a written summary. An improvement plan requires a follow-up date. Results move to History. Promotion and compensation recommendations are advisory. No salary or job mutation occurs.

## Learning

1. Under **Learning → Courses**, HR or admin publishes a lesson with a title, category, skill and one short-answer check. New publications with the same exact title increment the version. An optional HTTPS video opens externally only when selected. Do not include personal data or credentials in links.
2. To attach a file, upload a company-wide Policy through Documents and obtain a clean scan and approval. Only approved, unexpired policies are eligible. Their visibility remains company-wide, including outside Learning. Downloads recheck current document status. Never upload restricted course material as a company policy.
3. Select up to 100 active learners per batch, due date, mandatory flag and per-person cost in company currency. The assignment keeps its version. Repeating an identical assignment returns success without new records or notifications. The delivery outbox records assignment and completion notices.
4. A learner starts their own lesson, reads it and answers the check. Matching ignores surrounding spaces and letter case. Failed attempts are counted and can be retried. A successful submission records a unique internal certificate and recipient name. Retrying returns the same certificate. Open it to print or save as PDF. One feedback submission per completed enrollment is allowed.
5. The calendar lists due dates by month. Overdue assignments remain accessible. Skills groups assigned courses by learner and skill, showing completed and outstanding versions. Staff can see assignment expenses and feedback. Other users see only their own assigned material and progress. Solutions are never returned.

## Controls and gaps

V21 adds review_cycles, appraisals, review_goals, evaluations, courses and enrollments. Shared V22 forces row security, adds scoped references and limits update privileges by column. Shared coordinators need reviews.write for cycles and people.write for training. Writes lock the company before checking state. Unique constraints protect assignments, ratings and certificate identifiers. Audit messages omit comments, solutions and assessment answers.

This first version supports a single peer and one manager per appraisal. Broader 360-degree panels, recurring cycle automation, reassignment, appeals, structured plan milestones, payroll integration and mapping to the generic approval inbox remain open. Skills show training gaps only. They do not establish proficiency. A single repeatable question does not establish regulatory compliance. There is no proctored assessment, video hosting, third-party credential verification, automatic renewal, training reimbursement or live scanner verification. Review feedback visibility, retention, reporting scale and production access before real use.
