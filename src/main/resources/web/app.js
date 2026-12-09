const CATEGORIES = [
    "Electronics", "Bags", "ID Cards & Documents", "Books & Stationery",
    "Keys", "Clothing & Accessories", "Water Bottles & Lunchboxes", "Other"
];

let token = localStorage.getItem("campus_token") || "";
let currentUser = null;
let selectedSearchId = null;

// Initialize category dropdowns and default date
document.addEventListener("DOMContentLoaded", () => {
    const fCat = document.getElementById("f-category");
    const rCat = document.getElementById("rep-category");
    CATEGORIES.forEach(c => {
        fCat.innerHTML += `<option value="${c}">${c}</option>`;
        rCat.innerHTML += `<option value="${c}">${c}</option>`;
    });
    document.getElementById("rep-date").value = new Date().toISOString().slice(0, 10);

    if (token) restoreSession();
});

async function api(url, method = "GET", params = null) {
    const opts = { method, headers: {} };
    if (token) opts.headers["X-Session-Token"] = token;
    if (params) {
        opts.headers["Content-Type"] = "application/x-www-form-urlencoded";
        opts.body = new URLSearchParams(params).toString();
    }
    const res = await fetch(url, opts);
    const data = await res.json();
    if (!res.ok) throw new Error(data.error || "Request failed");
    return data;
}

function toast(msg, isError = false) {
    const el = document.getElementById("toast");
    el.textContent = msg;
    el.className = "toast" + (isError ? " error" : "");
    setTimeout(() => el.classList.add("hidden"), 3200);
}

// -------------------------------------------------------------------------
// Auth Flows
// -------------------------------------------------------------------------

document.getElementById("show-register-btn").onclick = () => {
    document.getElementById("login-card").classList.add("hidden");
    document.getElementById("register-card").classList.remove("hidden");
};
document.getElementById("show-login-btn").onclick = () => {
    document.getElementById("register-card").classList.add("hidden");
    document.getElementById("login-card").classList.remove("hidden");
};
document.getElementById("reg-role").onchange = (e) => {
    document.getElementById("reg-id-label").textContent = e.target.value === "FACULTY" ? "Employee ID" : "USN";
};

document.getElementById("login-form").onsubmit = async (e) => {
    e.preventDefault();
    try {
        const res = await api("/api/login", "POST", {
            email: document.getElementById("login-email").value,
            password: document.getElementById("login-password").value
        });
        token = res.token;
        localStorage.setItem("campus_token", token);
        enterApp(res.user);
    } catch (err) {
        toast(err.message, true);
    }
};

document.getElementById("register-form").onsubmit = async (e) => {
    e.preventDefault();
    try {
        await api("/api/register", "POST", {
            name: document.getElementById("reg-name").value,
            email: document.getElementById("reg-email").value,
            role: document.getElementById("reg-role").value,
            usnOrEmpId: document.getElementById("reg-id").value,
            phone: document.getElementById("reg-phone").value,
            password: document.getElementById("reg-password").value
        });
        toast("Registered successfully! Please sign in.");
        document.getElementById("login-email").value = document.getElementById("reg-email").value;
        document.getElementById("register-form").reset();
        document.getElementById("show-login-btn").click();
    } catch (err) {
        toast(err.message, true);
    }
};

async function restoreSession() {
    try {
        const user = await api("/api/me");
        enterApp(user);
    } catch {
        localStorage.removeItem("campus_token");
        token = "";
    }
}

document.getElementById("logout-btn").onclick = async () => {
    try { await api("/api/logout", "POST"); } catch {}
    token = "";
    currentUser = null;
    localStorage.removeItem("campus_token");
    document.getElementById("app-view").classList.add("hidden");
    document.getElementById("auth-view").classList.remove("hidden");
};

// -------------------------------------------------------------------------
// Navigation & Workspace
// -------------------------------------------------------------------------

function enterApp(user) {
    currentUser = user;
    document.getElementById("auth-view").classList.add("hidden");
    document.getElementById("app-view").classList.remove("hidden");

    document.getElementById("sidebar-role").textContent = user.role + " PORTAL";
    document.getElementById("user-name").textContent = user.name;
    document.getElementById("user-id-text").textContent = user.usnOrEmpId;
    document.getElementById("user-avatar").textContent = user.name.split(" ").map(p => p[0]).slice(0, 2).join("").toUpperCase();

    const isAdmin = user.role === "ADMIN";
    document.getElementById("quick-report-btns").classList.toggle("hidden", isAdmin);

    const nav = document.getElementById("sidebar-nav");
    const links = isAdmin
        ? [
            { id: "overview", label: "Admin Overview" },
            { id: "search", label: "Search & Browse" },
            { id: "admin-claims", label: "Manage Claims" },
            { id: "admin-reports", label: "Manage Reports" }
        ]
        : [
            { id: "overview", label: "Dashboard" },
            { id: "search", label: "Search & Browse" },
            { id: "lost", label: "Report Lost Item" },
            { id: "found", label: "Report Found Item" },
            { id: "my", label: "My Reports & Claims" }
        ];

    nav.innerHTML = links.map(l =>
        `<button class="nav-btn" data-sec="${l.id}" onclick="switchSection('${l.id}')">${l.label}</button>`
    ).join("");

    switchSection("overview");
}

function switchSection(id) {
    document.querySelectorAll(".nav-btn").forEach(b => b.classList.toggle("active", b.dataset.sec === id));
    document.querySelectorAll(".section").forEach(s => s.classList.add("hidden"));

    const titles = {
        overview: currentUser.role === "ADMIN" ? "Admin Overview" : "Dashboard",
        search: "Search & Browse Items",
        lost: "Report Lost Item",
        found: "Report Found Item",
        my: "My Reports & Claims",
        "admin-claims": "Manage Ownership Claims",
        "admin-reports": "Manage All Reports"
    };
    document.getElementById("page-title").textContent = titles[id] || "Dashboard";

    if (id === "lost" || id === "found") {
        setupReportForm(id.toUpperCase());
        document.getElementById("sec-report").classList.remove("hidden");
    } else {
        document.getElementById("sec-" + id).classList.remove("hidden");
    }

    if (id === "overview") loadOverview();
    if (id === "search") loadSearch();
    if (id === "my") loadMySection();
    if (id === "admin-claims") loadAdminClaims();
    if (id === "admin-reports") loadAdminReports();
}

document.getElementById("refresh-btn").onclick = () => {
    const active = document.querySelector(".nav-btn.active");
    if (active) switchSection(active.dataset.sec);
};

// -------------------------------------------------------------------------
// Overview
// -------------------------------------------------------------------------

async function loadOverview() {
    document.getElementById("welcome-heading").textContent =
        currentUser.role === "ADMIN" ? "Administrator Control Panel" : "Welcome back, " + currentUser.name;
    document.getElementById("welcome-sub").textContent =
        currentUser.role === "ADMIN"
            ? "Verify ownership claims, remove spam entries, and mark recovered items returned."
            : `${currentUser.role} • ${currentUser.email} — Search found items or report something lost.`;

    const [stats, items] = await Promise.all([api("/api/stats"), api("/api/items")]);

    const cards = currentUser.role === "ADMIN"
        ? [
            { lbl: "Active Lost Items", val: stats.lost, color: "#b91c1c" },
            { lbl: "Active Found Items", val: stats.found, color: "#0369a1" },
            { lbl: "Returned Items", val: stats.returned, color: "#15803d" },
            { lbl: `Pending Claims (${stats.users} users)`, val: stats.pendingClaims, color: "#b45309" }
        ]
        : [
            { lbl: "Active Lost Items", val: stats.lost, color: "#b91c1c" },
            { lbl: "Active Found Items", val: stats.found, color: "#0369a1" },
            { lbl: "Returned Items", val: stats.returned, color: "#15803d" },
            { lbl: "My Posted Reports", val: stats.myReports, color: "#0f766e" }
        ];

    document.getElementById("stats-grid").innerHTML = cards.map(c => `
        <div class="card stat-card">
            <div class="stat-bar" style="background:${c.color}"></div>
            <div class="stat-val">${c.val}</div>
            <div class="stat-lbl">${c.lbl}</div>
        </div>
    `).join("");

    document.getElementById("recent-tbody").innerHTML = items.slice(0, 6).map(i => `
        <tr onclick="switchSection('search')">
            <td><span class="pill pill-${i.type}">${i.type}</span></td>
            <td><strong>${esc(i.name)}</strong></td>
            <td>${esc(i.category)}</td>
            <td>${esc(i.location)}</td>
            <td>${esc(i.date)}</td>
            <td><span class="pill pill-${i.status}">${i.status}</span></td>
        </tr>
    `).join("");
}

// -------------------------------------------------------------------------
// Search & Detail Preview
// -------------------------------------------------------------------------

document.getElementById("search-btn").onclick = loadSearch;
document.getElementById("reset-search-btn").onclick = () => {
    ["f-keyword", "f-location", "f-date"].forEach(id => document.getElementById(id).value = "");
    document.getElementById("f-category").value = "All";
    document.getElementById("f-type").value = "ALL";
    document.getElementById("f-status").value = "ALL";
    loadSearch();
};

async function loadSearch() {
    const q = new URLSearchParams({
        keyword: document.getElementById("f-keyword").value,
        category: document.getElementById("f-category").value,
        location: document.getElementById("f-location").value,
        date: document.getElementById("f-date").value,
        type: document.getElementById("f-type").value,
        status: document.getElementById("f-status").value
    });
    const items = await api("/api/items?" + q.toString());
    const tbody = document.getElementById("search-tbody");

    if (!items.length) {
        tbody.innerHTML = `<tr><td colspan="7" class="muted">No items match your filters.</td></tr>`;
        document.getElementById("search-detail").innerHTML = `<p class="muted">Select an item to preview.</p>`;
        return;
    }

    tbody.innerHTML = items.map(i => `
        <tr data-id="${i.id}" class="${i.id === selectedSearchId ? "selected" : ""}">
            <td>#${i.id}</td>
            <td><span class="pill pill-${i.type}">${i.type}</span></td>
            <td><strong>${esc(i.name)}</strong></td>
            <td>${esc(i.category)}</td>
            <td>${esc(i.location)}</td>
            <td>${esc(i.date)}</td>
            <td><span class="pill pill-${i.status}">${i.status}</span></td>
        </tr>
    `).join("");

    tbody.querySelectorAll("tr").forEach((tr, idx) => {
        tr.onclick = () => {
            selectedSearchId = items[idx].id;
            tbody.querySelectorAll("tr").forEach(r => r.classList.remove("selected"));
            tr.classList.add("selected");
            renderDetail(items[idx]);
        };
    });

    const initial = items.find(i => i.id === selectedSearchId) || items[0];
    selectedSearchId = initial.id;
    renderDetail(initial);
}

function renderStepper(status) {
    if (status === "RESOLVED") {
        return `<span class="done">LOST</span> &rarr; <span class="curr">&#9679; RESOLVED</span>`;
    }
    const steps = ["LOST", "FOUND", "CLAIMED", "RETURNED"];
    const currIdx = steps.indexOf(status);
    return steps.map((s, idx) => {
        if (idx === currIdx) return `<span class="curr">&#9679; ${s}</span>`;
        if (idx < currIdx) return `<span class="done">${s}</span>`;
        return `<span>${s}</span>`;
    }).join(" &rarr; ");
}

function renderDetail(item) {
    const canMatch = item.type === "LOST" && item.status === "LOST";
    const canClaim = item.type === "FOUND" && item.status === "FOUND"
        && currentUser.role !== "ADMIN" && item.userId !== currentUser.id;

    document.getElementById("search-detail").innerHTML = `
        <div class="detail-img">
            ${item.imagePath ? `<img src="${esc(item.imagePath)}" alt="Item">` : "No photo attached"}
        </div>
        <div class="card-header" style="margin-bottom:4px">
            <h3>${esc(item.name)}</h3>
            <span class="pill pill-${item.status}">${item.status}</span>
        </div>
        <div class="stepper">${renderStepper(item.status)}</div>
        <p style="font-size:13px;line-height:1.65;color:var(--muted);margin:0 0 12px">
            <strong>Type:</strong> ${item.type}<br>
            <strong>Category:</strong> ${esc(item.category)}<br>
            <strong>Location:</strong> ${esc(item.location)}<br>
            <strong>Date:</strong> ${esc(item.date)}<br>
            <strong>Reported by:</strong> ${esc(item.reporterName)}
        </p>
        <p style="font-size:13px;background:var(--subtle);padding:10px 12px;border-radius:8px;margin:0 0 14px">
            ${esc(item.description)}
        </p>
        <div class="row-actions">
            ${canMatch ? `<button class="btn btn-primary" onclick='openMatches(${item.id}, "${esc(item.name)}")'>View Top 5 Matches</button>` : ""}
            ${canClaim ? `<button class="btn btn-primary" onclick='openClaimModal(${item.id}, "${esc(item.name)}", "${esc(item.verificationQuestion)}")'>Claim This Item</button>` : ""}
        </div>
    `;
}

// -------------------------------------------------------------------------
// Report Lost / Found
// -------------------------------------------------------------------------

function setupReportForm(type) {
    document.getElementById("rep-type").value = type;
    const isFound = type === "FOUND";
    document.getElementById("report-heading").textContent = isFound ? "Report a Found Item" : "Report a Lost Item";
    document.getElementById("report-sub").textContent = isFound
        ? "Set a verification question so only the true owner can claim this item."
        : "Describe the item you lost to find potential matches.";
    document.getElementById("rep-loc-label").textContent = isFound ? "Found Location *" : "Last-Seen Location *";
    document.getElementById("rep-verify-group").classList.toggle("hidden", !isFound);
    document.getElementById("rep-question").required = isFound;
    document.getElementById("rep-answer").required = isFound;
}

document.getElementById("rep-image").onchange = (e) => {
    const file = e.target.files[0];
    const prev = document.getElementById("rep-preview");
    if (!file) { prev.classList.add("hidden"); return; }
    const reader = new FileReader();
    reader.onload = () => { prev.src = reader.result; prev.classList.remove("hidden"); };
    reader.readAsDataURL(file);
};

function clearReportPreview() {
    document.getElementById("rep-preview").classList.add("hidden");
}

document.getElementById("report-form").onsubmit = async (e) => {
    e.preventDefault();
    const file = document.getElementById("rep-image").files[0];
    let imageData = "", imageName = "";
    if (file) {
        imageName = file.name;
        imageData = await readFileAsDataUrl(file);
    }

    try {
        await api("/api/items", "POST", {
            type: document.getElementById("rep-type").value,
            name: document.getElementById("rep-name").value,
            category: document.getElementById("rep-category").value,
            location: document.getElementById("rep-location").value,
            date: document.getElementById("rep-date").value,
            description: document.getElementById("rep-desc").value,
            question: document.getElementById("rep-question").value,
            answer: document.getElementById("rep-answer").value,
            imageData,
            imageName
        });
        toast("Report submitted successfully!");
        document.getElementById("report-form").reset();
        document.getElementById("rep-date").value = new Date().toISOString().slice(0, 10);
        clearReportPreview();
        switchSection("search");
    } catch (err) {
        toast(err.message, true);
    }
};

function readFileAsDataUrl(file) {
    return new Promise((resolve) => {
        const reader = new FileReader();
        reader.onload = () => resolve(reader.result);
        reader.readAsDataURL(file);
    });
}

// -------------------------------------------------------------------------
// Matching & Claim Verification Modals
// -------------------------------------------------------------------------

async function openMatches(lostItemId, lostName) {
    try {
        const matches = await api("/api/matches?itemId=" + lostItemId);
        const body = matches.length
            ? `<table>
                <thead><tr><th>Score</th><th>Found Item</th><th>Location</th><th>Match Reasons</th><th>Action</th></tr></thead>
                <tbody>
                ${matches.map(m => `
                    <tr>
                        <td><strong>${m.score}%</strong></td>
                        <td>${esc(m.item.name)}</td>
                        <td>${esc(m.item.location)}</td>
                        <td class="muted">${esc(m.reasons)}</td>
                        <td>
                            ${m.item.userId !== currentUser.id
                                ? `<button class="btn btn-primary btn-sm" onclick='openClaimModal(${m.item.id}, "${esc(m.item.name)}", "${esc(m.item.verificationQuestion)}")'>Claim</button>`
                                : `<span class="muted">Your post</span>`}
                        </td>
                    </tr>
                `).join("")}
                </tbody>
              </table>`
            : `<p class="muted">No matching active Found items found yet.</p>`;

        openModal("Top 5 Matches for: " + lostName, body);
    } catch (err) {
        toast(err.message, true);
    }
}

function openClaimModal(itemId, itemName, question) {
    openModal("Verify Ownership: " + itemName, `
        <form id="claim-form" class="stack-form">
            <div style="background:var(--subtle);padding:12px;border-radius:8px;font-size:13.5px">
                <strong>Finder's Verification Question:</strong><br>
                <em>${esc(question)}</em>
            </div>
            <label>Your Answer
                <input type="text" id="claim-ans" placeholder="Type exact answer" required>
            </label>
            <div class="row-actions right">
                <button type="button" class="btn btn-secondary" onclick="closeModal()">Cancel</button>
                <button type="submit" class="btn btn-primary">Verify &amp; Submit Claim</button>
            </div>
        </form>
    `);
    document.getElementById("claim-form").onsubmit = async (e) => {
        e.preventDefault();
        try {
            await api("/api/claims", "POST", {
                itemId: String(itemId),
                answer: document.getElementById("claim-ans").value
            });
            closeModal();
            toast("Answer verified! Claim sent to Admin for approval.");
        } catch (err) {
            toast(err.message, true);
        }
    };
}

// -------------------------------------------------------------------------
// My Reports & Claims + Edit
// -------------------------------------------------------------------------

async function loadMySection() {
    const [myItems, myClaims] = await Promise.all([api("/api/my-items"), api("/api/my-claims")]);

    document.getElementById("my-items-tbody").innerHTML = myItems.length
        ? myItems.map(i => `
            <tr>
                <td>#${i.id}</td>
                <td><span class="pill pill-${i.type}">${i.type}</span></td>
                <td><strong>${esc(i.name)}</strong></td>
                <td>${esc(i.location)}</td>
                <td>${esc(i.date)}</td>
                <td><span class="pill pill-${i.status}">${i.status}</span></td>
                <td class="row-actions">
                    ${i.status !== "RETURNED" && i.status !== "RESOLVED" ? `<button class="btn btn-secondary btn-sm" onclick='openEditModal(${JSON.stringify(i)})'>Edit</button>` : ""}
                    ${i.type === "LOST" && i.status === "LOST" ? `<button class="btn btn-primary btn-sm" onclick='openMatches(${i.id}, "${esc(i.name)}")'>Matches</button>` : ""}
                    ${i.type === "LOST" && i.status === "LOST" ? `<button class="btn btn-success btn-sm" onclick="resolveLost(${i.id}, false)">Mark Resolved</button>` : ""}
                </td>
            </tr>
        `).join("")
        : `<tr><td colspan="7" class="muted">You haven't posted any reports yet.</td></tr>`;

    document.getElementById("my-claims-tbody").innerHTML = myClaims.length
        ? myClaims.map(c => `
            <tr>
                <td>#${c.id}</td>
                <td><strong>${esc(c.itemName)}</strong></td>
                <td>${esc(c.question)}</td>
                <td>${esc(c.answerGiven)}</td>
                <td><span class="pill pill-${c.status}">${c.status}</span></td>
                <td>
                    ${c.status === "APPROVED"
                        ? `<strong>${esc(c.finderName)}</strong><br><span class="muted">${esc(c.finderPhone)} &bull; ${esc(c.finderEmail)}<br>Collect via Finder / Campus Desk (${esc(c.itemLocation)})</span>`
                        : (c.status === "PENDING" ? `<span class="muted">Awaiting Admin approval</span>` : `<span class="muted">-</span>`)}
                </td>
            </tr>
        `).join("")
        : `<tr><td colspan="6" class="muted">No claims submitted yet.</td></tr>`;
}

function openEditModal(item) {
    openModal("Edit Report #" + item.id, `
        <form id="edit-form" class="stack-form">
            <label>Item Name <input type="text" id="ed-name" value="${esc(item.name)}" required></label>
            <label>Category
                <select id="ed-cat">${CATEGORIES.map(c => `<option ${c === item.category ? "selected" : ""}>${c}</option>`).join("")}</select>
            </label>
            <div class="grid-2">
                <label>Location <input type="text" id="ed-loc" value="${esc(item.location)}" required></label>
                <label>Date <input type="date" id="ed-date" value="${esc(item.date)}" required></label>
            </div>
            <label>Description <textarea id="ed-desc" rows="3" required>${esc(item.description)}</textarea></label>
            ${item.type === "FOUND" ? `
                <label>Verification Question <input type="text" id="ed-q" value="${esc(item.verificationQuestion)}" required></label>
                <label>Verification Answer <input type="text" id="ed-a" required placeholder="Re-enter or update answer"></label>
            ` : ""}
            <div class="row-actions right">
                <button type="button" class="btn btn-secondary" onclick="closeModal()">Cancel</button>
                <button type="submit" class="btn btn-primary">Save Changes</button>
            </div>
        </form>
    `);

    document.getElementById("edit-form").onsubmit = async (e) => {
        e.preventDefault();
        try {
            await api("/api/items/update", "POST", {
                id: String(item.id),
                name: document.getElementById("ed-name").value,
                category: document.getElementById("ed-cat").value,
                location: document.getElementById("ed-loc").value,
                date: document.getElementById("ed-date").value,
                description: document.getElementById("ed-desc").value,
                question: document.getElementById("ed-q") ? document.getElementById("ed-q").value : "",
                answer: document.getElementById("ed-a") ? document.getElementById("ed-a").value : ""
            });
            closeModal();
            toast("Report updated!");
            loadMySection();
        } catch (err) {
            toast(err.message, true);
        }
    };
}

// -------------------------------------------------------------------------
// Admin Controls
// -------------------------------------------------------------------------

document.getElementById("admin-claim-filter").onchange = loadAdminClaims;

async function loadAdminClaims() {
    const filter = document.getElementById("admin-claim-filter").value;
    let claims = await api("/api/admin/claims");
    if (filter !== "ALL") claims = claims.filter(c => c.status === filter);

    document.getElementById("admin-claims-tbody").innerHTML = claims.length
        ? claims.map(c => `
            <tr>
                <td>#${c.id}</td>
                <td><strong>${esc(c.itemName)}</strong></td>
                <td>${esc(c.claimantName)}<br><span class="muted">${esc(c.claimantEmail)}</span></td>
                <td>${esc(c.question)}</td>
                <td>${esc(c.answerGiven)}</td>
                <td>${esc(c.expectedAnswer)}</td>
                <td><span class="pill pill-${c.status}">${c.status}</span></td>
                <td class="row-actions">
                    ${c.status === "PENDING" ? `
                        <button class="btn btn-success btn-sm" onclick="decideClaim(${c.id}, 'approve')">Approve</button>
                        <button class="btn btn-danger btn-sm" onclick="decideClaim(${c.id}, 'reject')">Reject</button>
                    ` : "-"}
                </td>
            </tr>
        `).join("")
        : `<tr><td colspan="8" class="muted">No claims in this category.</td></tr>`;
}

async function decideClaim(claimId, action) {
    try {
        await api("/api/admin/claims/" + action, "POST", { claimId: String(claimId) });
        toast(action === "approve" ? "Claim approved! Item marked CLAIMED." : "Claim rejected.");
        loadAdminClaims();
    } catch (err) {
        toast(err.message, true);
    }
}

async function loadAdminReports() {
    const items = await api("/api/items");
    document.getElementById("admin-reports-tbody").innerHTML = items.map(i => `
        <tr>
            <td>#${i.id}</td>
            <td><span class="pill pill-${i.type}">${i.type}</span></td>
            <td><strong>${esc(i.name)}</strong></td>
            <td>${esc(i.category)}</td>
            <td>${esc(i.location)}</td>
            <td>${esc(i.reporterName)}</td>
            <td><span class="pill pill-${i.status}">${i.status}</span></td>
            <td class="row-actions">
                ${i.type === "FOUND" && i.status !== "RETURNED" ? `<button class="btn btn-success btn-sm" onclick="markReturned(${i.id})">Mark Returned</button>` : ""}
                ${i.type === "LOST" && i.status === "LOST" ? `<button class="btn btn-primary btn-sm" onclick="resolveLost(${i.id}, true)">Mark Resolved</button>` : ""}
                <button class="btn btn-danger btn-sm" onclick="deleteReport(${i.id})">Delete</button>
            </td>
        </tr>
    `).join("");
}

async function resolveLost(itemId, isAdminView) {
    try {
        await api("/api/items/resolve", "POST", { itemId: String(itemId) });
        toast("Lost report marked as RESOLVED.");
        if (isAdminView) loadAdminReports();
        else loadMySection();
    } catch (err) {
        toast(err.message, true);
    }
}

async function markReturned(itemId) {
    try {
        await api("/api/admin/items/return", "POST", { itemId: String(itemId) });
        toast("Item marked as RETURNED.");
        loadAdminReports();
    } catch (err) {
        toast(err.message, true);
    }
}

async function deleteReport(itemId) {
    if (!confirm("Delete report #" + itemId + " permanently?")) return;
    try {
        await api("/api/admin/items/delete", "POST", { itemId: String(itemId) });
        toast("Report deleted.");
        loadAdminReports();
    } catch (err) {
        toast(err.message, true);
    }
}

// Modal helpers
function openModal(title, html) {
    document.getElementById("modal-title").textContent = title;
    document.getElementById("modal-body").innerHTML = html;
    document.getElementById("modal-backdrop").classList.remove("hidden");
}
function closeModal() {
    document.getElementById("modal-backdrop").classList.add("hidden");
}
document.getElementById("modal-close").onclick = closeModal;

function esc(s) {
    if (s == null) return "";
    return String(s).replace(/&/g, "&amp;").replace(/</g, "&lt;")
        .replace(/>/g, "&gt;").replace(/"/g, "&quot;");
}
