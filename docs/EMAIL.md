# Email notification module

SmartSchool ERP sends transactional emails through **Gmail SMTP, Brevo SMTP or Amazon SES SMTP** (or any other
SMTP server). Delivery is reliable and idempotent thanks to a **transactional outbox**.

## What is emailed, and when

| Email | Trigger | To | Attachment |
|-------|---------|----|------------|
| Admission confirmation | Student admitted | Parent | – |
| Attendance notification | Student newly marked **absent** | Parent | – |
| Fee payment receipt | Fee collected | Parent | Receipt PDF |
| Pending fee reminder | *Email reminders* button on Pending fees, and weekly (Mon 09:00 IST) | Parent | – |
| Exam notification | Exam created | Parents of the class | – |
| Report card | Results published | Parent | Report card PDF |
| Teacher salary slip | Salary paid | Employee | Salary slip PDF |
| School announcement | Notice created with "notify users" | Users in the notice audience | – |
| Forgot password | `/forgot-password` or `POST /api/auth/forgot-password` | User | – |
| OTP verification | Profile → *Verify email* or `POST /api/auth/otp/send` | User | – |
| Simple message | Email → *Compose* or `POST /api/email/send` | Anyone | – |
| Test email | Email → Settings → *Send test* | Anyone | – |

Parents receive emails at the parent email entered at admission (or their portal login's email); employees at their
employee email. Nobody without an email address is emailed.

## How delivery works

```
 business transaction (e.g. collect fee)              EmailWorker (every 15 s and right after commit)
 ┌──────────────────────────────────────┐            ┌──────────────────────────────────────────────┐
 │ INSERT fee_payments, fee_receipts     │  commit    │ SELECT due ids                                │
 │ INSERT email_notifications (PENDING)  │ ─────────▶ │ UPDATE ... SET PROCESSING WHERE id=? AND due  │ atomic claim
 │ INSERT email_attachments (reference)  │            │ render PDF, send via SMTP                     │
 └──────────────────────────────────────┘            │ UPDATE SENT  |  PENDING + backoff  |  FAILED  │
                                                      └──────────────────────────────────────────────┘
```

* **Transactional outbox**: the email row is written in the same database transaction as the business change. If the
  payment rolls back, so does the email; if the mail server is down, the payment still succeeds and the email waits.
* **Deduplication**: every email has an event id (`FEE_RECEIPT:42`, `REPORT_CARD:7:15`...) that is unique per
  school, so the same event never produces two emails.
* **Atomic claiming**: a conditional `UPDATE` claims each row for exactly one worker, so several application instances
  can run safely. A claim expires after 5 minutes if a worker crashes (at-least-once delivery).
* **Retries**: 1 attempt + **3 retries** with exponential backoff and jitter: about 1, 2 and 4 minutes. Invalid
  addresses fail immediately. After the last retry the email is **FAILED**; owners can retry it (or all
  failed emails) from the Email page or the API.
* **Rate limiting**: the worker sends at most `MAIL_RATE_PER_MINUTE` (30) emails per minute per instance; password
  reset (3 per 15 min per account, 10 per IP), OTP (3 per 10 min), test emails (5 per 5 min) and simple emails
  (20 per 10 min) are limited per user/IP and answer HTTP 429 with `Retry-After`.
* **Multi-school isolation**: every email table has `school_id`; all queries and admin actions are scoped to the
  current school, so ids from another school are "not found".
* **Templates**: built-in professional HTML templates (responsive, inline styles, plain-text alternative). Schools
  can customise subject and body per template (Email → Templates) with live preview, switch templates off (except
  security emails) and reset to the built-in version. `{{name}}` inserts escaped text; `{{{name}}}` inserts HTML built
  by the system.

## Configuring a provider

SMTP credentials are **only** read from environment variables (never stored in the database, never shown in the
UI). Choose the provider and sender address under **Email → Settings**, then use **Send test**.

### Gmail SMTP
1. Turn on 2-Step Verification for the Google account.
2. Create an App Password: Google Account → Security → App passwords.
3. Set:
   ```
   MAIL_GMAIL_USERNAME=school.office@gmail.com
   MAIL_GMAIL_APP_PASSWORD=abcd efgh ijkl mnop
   ```
   Host `smtp.gmail.com:587` (STARTTLS). Gmail limits sending to about 500 recipients/day (2,000 for Workspace);
   the From address must be the account or a verified alias.

Put these settings in a `.env` file in the project folder (git ignores it) or in real environment variables. The app
reads both at startup.

### Brevo REST API (recommended)
1. Brevo > SMTP & API > API Keys: create an **API key** (starts with `xkeysib-`; an SMTP key does not work here).
2. Brevo > Senders: add and verify the address the emails come from.
3. In `.env`:
   ```
   MAIL_PROVIDER=BREVO
   BREVO_API_KEY=xkeysib-...
   MAIL_FROM_EMAIL=office@yourschool.example
   MAIL_FROM_NAME=SmartSchool ERP
   ```
The app calls `POST https://api.brevo.com/v3/smtp/email` over HTTPS, so it also works where SMTP ports are blocked. A wrong
key, an unverified sender or a bad address fails at once with Brevo's message; limits and outages are retried.

### Brevo SMTP
1. Brevo → SMTP & API → SMTP: copy the SMTP login and generate an SMTP key.
2. Verify your sender (Senders & IP) and authenticate your domain (SPF/DKIM).
3. Set:
   ```
   MAIL_BREVO_LOGIN=7a1b2c001@smtp-brevo.com
   MAIL_BREVO_SMTP_KEY=xsmtpsib-...
   ```
   Host `smtp-relay.brevo.com:587`. The free plan allows 300 emails/day.

### Amazon SES SMTP
1. SES console (your region, e.g. `ap-south-1` Mumbai) → Verified identities: verify the domain (DKIM) or sender.
2. New accounts are in the **sandbox** (only verified recipients): request production access.
3. SMTP settings → Create SMTP credentials (these are *not* your IAM access keys).
4. Set:
   ```
   MAIL_SES_SMTP_USERNAME=AKIA...
   MAIL_SES_SMTP_PASSWORD=...
   MAIL_SES_REGION=ap-south-1
   ```
   Host `email-smtp.<region>.amazonaws.com:587`. About USD 0.10 per 1,000 emails.

### Any other SMTP server
```
MAIL_SMTP_HOST=smtp.example.com
MAIL_SMTP_PORT=587
MAIL_SMTP_USERNAME=...
MAIL_SMTP_PASSWORD=...
MAIL_SMTP_STARTTLS=true      # or MAIL_SMTP_SSL=true for port 465
```

### Other settings

| Variable | Default | Meaning |
|----------|---------|---------|
| `MAIL_PROVIDER` | `LOG` | Provider until an admin saves settings (`LOG` only writes emails to the log) |
| `MAIL_FROM_EMAIL`, `MAIL_FROM_NAME` | – | Default sender until set in settings |
| `APP_BASE_URL` | `http://localhost:8080` | Public URL used in links (password reset, portal buttons) |
| `MAIL_WORKER_ENABLED` | `true` | Run the background sender on this instance |
| `MAIL_WORKER_INTERVAL_MS` | `15000` | Polling interval |
| `MAIL_BATCH_SIZE` | `20` | Emails claimed per run |
| `MAIL_MAX_RETRIES` | `3` | Retries after the first attempt |
| `MAIL_BACKOFF_BASE_SECONDS` | `60` | First retry delay (doubles each retry) |
| `MAIL_RATE_PER_MINUTE` | `30` | Outbound limit per instance |
| `MAIL_FEE_REMINDER_CRON` | `0 0 9 * * MON` | Weekly fee reminders (`-` disables) |

### Deliverability checklist
* Send from your own domain and publish **SPF**, **DKIM** (from the provider) and a **DMARC** record.
* Use a monitored Reply-to address (Email → Settings).
* Keep parent email addresses up to date; FAILED emails show the provider's error on the email detail page.

## API

All under `/api` with `Authorization: Bearer <token>` (see the README for login).

| Method | Path | Role |
|--------|------|------|
| GET | `/api/email/stats` | ADMIN |
| GET | `/api/email/notifications?status=&template=&q=&page=&size=` | ADMIN |
| GET | `/api/email/notifications/{id}` | ADMIN |
| POST | `/api/email/notifications/{id}/retry` | ADMIN |
| POST | `/api/email/notifications/{id}/cancel` | ADMIN |
| POST | `/api/email/retry-failed` | ADMIN |
| POST | `/api/email/send` `{"to","subject","message"}` | ADMIN |
| POST | `/api/email/test` `{"to"}` | ADMIN |
| GET/PUT | `/api/email/settings` | ADMIN |
| GET | `/api/email/templates`, PUT/DELETE `/api/email/templates/{KEY}` | ADMIN |
| POST | `/api/email/fee-reminders?classId=` | ADMIN, ACCOUNTANT |
| POST | `/api/auth/forgot-password` `{"usernameOrEmail"}` | public |
| POST | `/api/auth/reset-password` `{"token","newPassword","confirmPassword"}` | public |
| POST | `/api/auth/otp/send` / `/api/auth/otp/verify` `{"code"}` | signed-in user |

## Database (migration `V4__email.sql`)

`email_settings`, `email_templates`, `email_notifications` (outbox, unique `school_id + event_id`, index on
`status, next_attempt_at`), `email_attachments` (bytes or a PDF reference), `password_reset_tokens` (SHA-256 of the
token, single use, 30 min), `otp_codes` (salted hash, 10 min, 5 attempts) and `users.email_verified`.

## Operations
* **History dashboard**: Administration → Email shows pending/processing/sent/failed counts, search, preview of each
  email, retry and cancel.
* Logs: `Email 12 (FEE_RECEIPT) sent to ...`, retries and failures with the provider error.
* Cleanup: sent emails stay for audit; purge old rows periodically if needed, e.g.
  `DELETE FROM email_notifications WHERE status='SENT' AND created_at < NOW() - INTERVAL 1 YEAR;`
