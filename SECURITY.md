# Security policy

## Supported versions

Security fixes go into the newest version only: the [latest release](https://github.com/Paarth2006/Zeitreise/releases/latest)
and the [website](https://paarth2006.github.io/Zeitreise/). Please update before reporting a problem.

## Reporting a vulnerability

**Please don't open a public issue.** Use the [private report form](https://github.com/Paarth2006/Zeitreise/security/advisories/new)
instead. Only the maintainer and the people invited to the report can read it.

Please include:

* what an attacker could do
* the steps to reproduce it
* the platform and the app version

Never include real passwords, keys or other people's data. Zeitreise is maintained by one person in their free time, so
a reply may take a few days. Please give the fix a chance to be released before you publish details.

## What matters most

* reading or changing another user's account or synced progress
* leaking a password, a sign-in session or a Gemini key
* a secret published in the repository, a release or the website

## What is not a vulnerability

* **The Supabase address and publishable key inside the app.** They are public by design. Row-level security, set up in
  [`supabase/setup.sql`](supabase/setup.sql), is what protects each user's data. A way around it is a vulnerability.
* **Problems in Wikipedia, Supabase or Gemini themselves.** Please report those to the service concerned.

When you test, use only accounts you created yourself, and don't overload the services.
