# Subscription: 10-login free trial and license keys

## How it works for a school

* A new installation starts a **free trial of 10 logins** (per school).
* **Every successful sign-in** by anyone (administrator, teacher, parent, student; website or API) uses one trial
  login. Wrong passwords do not count. The count is taken atomically in the database, so simultaneous sign-ins can
  never exceed 10.
* When 3 or fewer are left, owners see a warning banner.
* After the 10th login:
  * other users' sign-ins are refused ("The free trial has ended. Ask your school administrator...");
  * API logins get **HTTP 402 Payment Required**;
  * an **owner can still sign in**, but only reaches **Administration → Subscription** (and can sign out) until
    a plan is activated;
  * sessions opened before the limit keep working until they end.
* Activating a **license key** switches the school to a paid plan (MONTHLY or YEARLY) with **unlimited logins** until
  the key's expiry date. The restriction is lifted immediately. 15 days before expiry owners see a reminder;
  after expiry new sign-ins are refused again until a new key is activated.

## License keys

A key looks like `SSL1.<payload>.<signature>`. The payload holds the school code, plan, expiry date and a unique
license id; the signature is **Ed25519**. Installations only have the vendor's **public key**, so a school cannot
create keys even though it runs the server. Each key works **once** and only for the school code it was issued for
(see Administration → Subscription for the code).

### Vendor: one-time key pair

```bash
openssl genpkey -algorithm ed25519 -out vendor-private.pem        # keep this file secret and backed up
# Private key for the vendor's issuing instance:
openssl pkey -in vendor-private.pem -outform DER | base64 | tr -d '\n'
# Public key for every school installation:
openssl pkey -in vendor-private.pem -pubout -outform DER | base64 | tr -d '\n'
```

### Every school installation

```
SUBSCRIPTION_LICENSE_PUBLIC_KEY=MCowBQYDK2VwAyEA...      # vendor public key (base64 DER)
SUBSCRIPTION_ENFORCE=true                                # default
SUBSCRIPTION_TRIAL_LOGINS=10                             # used when a school's subscription row is created
```

### Vendor: issuing keys

Run one private instance (never a school's server) with:

```
SUBSCRIPTION_LICENSE_PRIVATE_KEY=MC4CAQAwBQYDK2VwBCIEI...
SUBSCRIPTION_VENDOR_TOKEN=<long random string>
```

Then issue a key:

```bash
curl -X POST https://vendor.example.com/api/vendor/licenses \
     -H "X-Vendor-Token: $SUBSCRIPTION_VENDOR_TOKEN" -H 'Content-Type: application/json' \
     -d '{"schoolCode":"SSPS","plan":"YEARLY"}'            # or "months": 6, or "expiresOn": "2027-12-31"
# -> {"licenseKey":"SSL1.eyJsaWQiOi..."}
```

Without the token (or on a server without the private key) the endpoint answers 404.

### School: activating

* Web: **Administration → Subscription**, paste the key, **Activate**.
* API: `POST /api/subscription/activate` with `{"licenseKey": "..."}` (ADMIN; while the trial is still running).
* Status: `GET /api/subscription` (ADMIN).

Rejected keys: wrong signature ("not genuine"), another school's code, expired, or already used.

## Database (`V5__subscription.sql`)

* `subscriptions`: one row per school (plan, trial limit, logins used, total logins, expiry). Existing schools get a
  fresh 10-login trial when the migration runs.
* `subscription_licenses`: every activated key (unique license id), plan, expiry, who activated it.

## Notes

* Development and the test suite run with `SUBSCRIPTION_ENFORCE=false` (logins are counted, never blocked).
* To give a school more trial logins manually: `UPDATE subscriptions SET trial_login_limit = 20 WHERE school_id = 1;`
* Online payment (Razorpay, Stripe...) is not included: the vendor issues a key after receiving payment.
