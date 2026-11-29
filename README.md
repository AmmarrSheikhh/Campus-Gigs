<h1 align="center">Campus Gigs</h1>
<p align="center"><b>Campus work, well spent.</b><br>
A student freelance marketplace where students hire students and pay only when the work is approved.</p>

---
## 👥 Group Members

<div align="center">

<p><b>Section:</b> BSE-5A</p>

<table>
<tr>
<td align="center" width="200">
<h3>👨‍💻</h3>
<b>Ammar Arif</b><br>
<code>24L-3067</code>
</td>
<td align="center" width="200">
<h3>👩‍💻</h3>
<b>Zainab Sharif</b><br>
<code>24L-3078</code>
</td>
<td align="center" width="200">
<h3>👩‍💻</h3>
<b>Rida Fatima</b><br>
<code>23L-6021</code>
</td>
</tr>
</table>

</div>
---


---
## How it works

1. **Post a gig.** Describe the job, set a budget and deadline, and pick the skills you need.
2. **Get applications.** Freelancers send a short cover note, or you can invite someone directly.
3. **Hire one person.** The other applicants are told the gig has been filled.
4. **Work together.** Track tasks on a shared board. The freelancer submits the finished work.
5. **Approve and pay.** The held tokens go straight to the freelancer.

## Who it's for

### Clients: if you need something done
- Post gigs and edit them while they're still open
- Browse freelancers by skill, hourly rate or rating
- Check portfolios, finished gigs and reviews before hiring
- Invite a freelancer straight to your gig
- Cancel an open gig and get your tokens back
- Leave a 1 to 5 star review when the work is done

### Freelancers: if you have skills to sell
- Build a profile with your bio, skills and hourly rate
- Show your past projects in a portfolio
- Search open gigs by keyword, budget, deadline or skill
- Apply with a cover note, or accept or decline invitations
- Submit your work and get paid into your wallet
- Collect reviews that appear on your public profile

## Safe payments

Campus Gigs uses **tokens**, and payment is held in **escrow**.

- **Locked when you post.** The full budget is set aside right away.
- **Released when you approve.** The freelancer is paid as soon as you approve the work.
- **Refunded if nobody is hired.** Cancel an open gig and the tokens return to your wallet.
- **Every move is recorded.** Your activity page lists each hold, release and refund, and entries can't be edited afterward.

## Everything else you get

| Feature | What it does |
|---|---|
| Shared task board | A To do, Doing and Done board for each gig, shared by the client and the hired freelancer |
| Public profiles | Portfolio projects, completed gigs and client reviews on one page |
| Notifications | Updates on applications, invitations, board changes, reviews and disputes |
| Smart search | Filter and sort gigs and freelancers to find the right match fast |
| Contract view | Both sides see the agreed gig details in one place |
| Dispute center | Either side can open a dispute and ask an administrator to step in |

## Getting started

1. Open the site and choose **Create account**.
2. Pick **Client** or **Freelancer**, then add your name, email and password.
3. Sign in. You'll land on your own dashboard.
4. Clients: post your first gig. Freelancers: fill in your profile and add your skills.

**Forgot your password?** Use the reset option on the sign-in page. You'll get an email with a link that works once and expires after 30 minutes.

## Run it on your computer

1. Make sure SQL Server is running on port `1433` with the `CampusGigs` database.
2. Set your database password once in PowerShell, then close and reopen it:

   ```powershell
   [Environment]::SetEnvironmentVariable("CAMPUS_GIGS_DB_PASSWORD", "your_password", "User")
   ```

3. From the `campusgigs` folder, start the app:

   ```powershell
   .\run-campus-gigs.cmd
   ```

4. Your browser opens at **http://localhost:7070**.

You can also double-click `run-campus-gigs.cmd` in File Explorer. Press **Ctrl+C** in the terminal to stop the app.

If you see "Failed to fetch", the app isn't running. Always use `http://localhost:7070`, not the HTML file directly.

## Good to know

**Can I change a gig's budget after posting?**
No. The budget is already held in escrow. You can still edit the title, description, deadline and skills while the gig is open.

**What if I'm not happy with the work?**
Talk to the freelancer on the task board first. If you can't agree, open a dispute. The tokens are frozen until an administrator decides.

**How are disputes settled?**
An administrator releases the tokens to the freelancer, refunds them to the client, or splits them by percentage.

**Does my bid price matter?**
Your proposed bid is for information only. The gig's budget is what is held and paid.

**Who can be an administrator?**
Administrator accounts can't be created from the sign-up page. Administrators manage accounts, view the activity ledger and resolve disputes.

---

<p align="center">Campus Gigs: a student freelance marketplace.</p>
