# Project Reference Guide & Credentials (Personal Notes)

This file explains everything inside the **Campus Lost and Found System** in plain language — including the seeded login credentials, how data is stored, what sample data exists, and what each Java file does.

---

## 1. Seeded Login Credentials

These 3 accounts are automatically created on first startup in `LostFoundManager.java`:

| Role    | Name            | Email               | Password     | USN / Emp ID | Phone        |
|---------|-----------------|---------------------|--------------|--------------|--------------|
| ADMIN   | Campus Admin    | `admin@campus.edu`  | `admin123`   | `ADM001`     | `9876543210` |
| STUDENT | Aarav Sharma    | `aarav@campus.edu`  | `student123` | `1CR22CS001` | `9876501234` |
| FACULTY | Dr. Priya Nair  | `priya@campus.edu`  | `faculty123` | `EMP104`     | `9876505678` |

> **Security note:** Passwords are never saved in plain text — they are hashed using `SHA-256` (`MessageDigest`) before storing. Anyone can also register new `STUDENT` or `FACULTY` accounts from the login page.

---

## 2. How the Database / Storage Works

Instead of requiring a separate MySQL server, this lightweight version stores all records using **Java File Handling (Object Serialization)**:

- **Main data file:** `data/campus_data.ser` (created automatically the first time you run `Main.java`).
- **Uploaded photos folder:** `uploads/` (stores any item images uploaded through the form).
- *(To reset all data back to the initial sample records, simply stop the app and delete `data/campus_data.ser`.)*

### Data Stored Inside `data/campus_data.ser`

It holds **3 `ArrayList` collections** (just like 3 database tables):

1. **`users` (`ArrayList<User>`)**
   - `id`, `name`, `email`, `passwordHash`, `role` (`STUDENT` / `FACULTY` / `ADMIN`), `usnOrEmpId`, `phone`
2. **`items` (`ArrayList<Item>`)**
   - `id`, `userId`, `reporterName`, `type` (`LOST` / `FOUND`), `name`, `category`, `description`, `location`, `date`, `imagePath`, `status` (`LOST` / `FOUND` / `CLAIMED` / `RETURNED`), `verificationQuestion`, `verificationAnswer`
3. **`claims` (`ArrayList<Claim>`)**
   - `id`, `itemId`, `itemName`, `claimantId`, `claimantName`, `claimantEmail`, `question`, `expectedAnswer`, `answerGiven`, `status` (`PENDING` / `APPROVED` / `REJECTED`), `createdAt`

---

## 3. Pre-Seeded Sample Items & Verification Answers

When the app starts for the first time, these **6 items** and **1 claim** are already loaded so you can test everything right away:

| ID | Type  | Item Name                    | Category             | Location                    | Posted By      | Verification Question & Answer (for Found Items) |
|----|-------|------------------------------|----------------------|-----------------------------|----------------|--------------------------------------------------|
| 1  | LOST  | Student ID Card              | ID Cards & Documents | Sports Complex              | Aarav Sharma   | *(N/A - Lost item)* |
| 2  | FOUND | Apple AirPods Case           | Electronics          | Main Cafeteria              | Dr. Priya Nair | **Q:** What sticker is inside the case lid?<br>**A:** `Green dinosaur sticker` |
| 3  | FOUND | Casio fx-991EX Calculator    | Electronics          | Academic Block B            | Dr. Priya Nair | **Q:** What initials are written on the back cover?<br>**A:** `A.S.` |
| 4  | LOST  | Casio Scientific Calculator  | Electronics          | Academic Block B - Room 204 | Aarav Sharma   | *(N/A - Lost item)* |
| 5  | FOUND | Navy Blue Laptop Backpack    | Bags                 | Central Library - 2nd Floor | Dr. Priya Nair | **Q:** What is printed on the keychain on the front zip?<br>**A:** `Robotics Club` |
| 6  | LOST  | Blue Wildcraft Backpack      | Bags                 | Central Library             | Aarav Sharma   | *(N/A - Lost item)* |

- **Pre-seeded Claim #1:** Aarav Sharma submitted a `PENDING` claim for **Casio fx-991EX Calculator** (Item #3) with answer `A.S.` — log in as **Admin** (`admin@campus.edu` / `admin123`) → **Manage Claims** to approve or reject it.
- **Matching Pairs to Demo:**
  - Open **Search & Browse** → click **Blue Wildcraft Backpack** (ID #6) → click **View Top 5 Matches** → **Navy Blue Laptop Backpack** (ID #5) will appear as the top match!
  - Click **Claim** on it and enter `Robotics Club` (case-insensitive) to submit a new claim to Admin.

---

## 4. What Each of the 6 Java Files Does

| File | Role in the Project |
|------|---------------------|
| `User.java` | Data model class for a user account (`Serializable`). |
| `Item.java` | Data model class for a Lost or Found report (`Serializable`). |
| `Claim.java` | Data model class for a verification claim on a Found item (`Serializable`). |
| `LostFoundManager.java` | All core logic: registration, login + SHA-256 hashing, item CRUD, search filters, Top-5 matching score, claim verification, admin approvals, and reading/writing `data/campus_data.ser`. |
| `WebServer.java` | Uses Java's built-in `HttpServer` (`com.sun.net.httpserver`) to serve the web UI (`src/main/resources/web/`) and handle `/api/*` requests. |
| `Main.java` | Starts `WebServer` on port `8080` (or `PORT` env variable) and opens `http://localhost:8080` in your browser. |

---

## 5. How the Matching & Status Lifecycle Work

- **Top-5 Lost–Found Matching Score (out of 100):**
  - Same Category: **+40 points**
  - Shared keywords in Name & Description: **up to +30 points** (`10` pts per matching word)
  - Matching/overlapping Location: **+20 points**
  - Close Dates (0–1 days apart = **+10**, 2–4 days apart = **+5**)
- **Item Status Lifecycle:**
  1. `LOST` — Reported missing by owner.
  2. `FOUND` — Reported found with a verification question & answer.
  3. `CLAIMED` — Claimant answered correctly and Admin **approved** the claim.
  4. `RETURNED` — Admin marked the item as physically handed back to the owner.
