package com.campus.lostfound;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Core business logic and File I/O storage manager for the Campus Lost & Found
 * System.
 * Uses ArrayList collections, String matching, exception handling, and object
 * serialization.
 */
public class LostFoundManager {

    private static final String DATA_FILE = "data/campus_data.ser";
    private static final Set<String> STOP_WORDS = new HashSet<>(Arrays.asList(
            "the", "and", "for", "with", "near", "from", "that", "this", "was", "item", "lost", "found"));

    private List<User> users = new ArrayList<>();
    private List<Item> items = new ArrayList<>();
    private List<Claim> claims = new ArrayList<>();
    private int nextUserId = 1;
    private int nextItemId = 1;
    private int nextClaimId = 1;

    /** Holds a matched Found item with its computed score and reasons. */
    public static class MatchEntry {
        public final Item item;
        public final int score;
        public final String reasons;

        public MatchEntry(Item item, int score, String reasons) {
            this.item = item;
            this.score = score;
            this.reasons = reasons;
        }
    }

    public LostFoundManager() {
        loadData();
    }

    // -------------------------------------------------------------------------
    // Authentication & Registration
    // -------------------------------------------------------------------------

    public synchronized User register(String name, String email, String password,
            String role, String usnOrEmpId, String phone) {
        name = safeTrim(name);
        email = safeTrim(email).toLowerCase();
        role = safeTrim(role).toUpperCase();
        usnOrEmpId = safeTrim(usnOrEmpId);
        phone = safeTrim(phone);

        if (name.isEmpty())
            throw new IllegalArgumentException("Full name is required.");
        if (!email.contains("@") || !email.contains(".")) {
            throw new IllegalArgumentException("Please enter a valid campus email.");
        }
        if (!role.equals("STUDENT") && !role.equals("FACULTY")) {
            throw new IllegalArgumentException("Role must be STUDENT or FACULTY.");
        }
        if (usnOrEmpId.isEmpty())
            throw new IllegalArgumentException("USN / Employee ID is required.");
        if (phone.length() < 7)
            throw new IllegalArgumentException("Valid phone number is required.");
        if (password == null || password.length() < 6) {
            throw new IllegalArgumentException("Password must be at least 6 characters.");
        }

        for (User u : users) {
            if (u.getEmail().equalsIgnoreCase(email)) {
                throw new IllegalArgumentException("An account with this email already exists.");
            }
        }

        User newUser = new User(nextUserId++, name, email, hashPassword(password), role, usnOrEmpId, phone);
        users.add(newUser);
        saveData();
        return newUser;
    }

    public synchronized User login(String email, String password) {
        email = safeTrim(email).toLowerCase();
        if (email.isEmpty() || password == null || password.isEmpty()) {
            throw new IllegalArgumentException("Email and password are required.");
        }
        String hash = hashPassword(password);
        for (User u : users) {
            if (u.getEmail().equalsIgnoreCase(email) && u.getPasswordHash().equals(hash)) {
                return u;
            }
        }
        throw new IllegalArgumentException("Invalid email or password.");
    }

    public synchronized User findUserById(int id) {
        for (User u : users) {
            if (u.getId() == id)
                return u;
        }
        return null;
    }

    // -------------------------------------------------------------------------
    // Item Reporting, Editing & Search
    // -------------------------------------------------------------------------

    public synchronized Item addItem(User reporter, String type, String name, String category,
            String description, String location, String date,
            String imagePath, String question, String answer) {
        type = safeTrim(type).toUpperCase();
        name = safeTrim(name);
        category = safeTrim(category);
        description = safeTrim(description);
        location = safeTrim(location);
        date = safeTrim(date);
        question = safeTrim(question);
        answer = safeTrim(answer);

        validateItemFields(type, name, category, description, location, date, question, answer);

        String status = type.equals("LOST") ? "LOST" : "FOUND";
        Item item = new Item(
                nextItemId++, reporter.getId(), reporter.getName(), type, name,
                category, description, location, date, imagePath, status,
                type.equals("FOUND") ? question : "",
                type.equals("FOUND") ? answer : "");
        items.add(0, item); // newest first
        saveData();
        return item;
    }

    public synchronized Item updateItem(int itemId, User requester, String name, String category,
            String description, String location, String date,
            String imagePath, String question, String answer) {
        Item item = findItemById(itemId);
        if (item == null)
            throw new IllegalArgumentException("Item not found.");
        if (item.getUserId() != requester.getId() && !requester.getRole().equals("ADMIN")) {
            throw new IllegalArgumentException("You can only edit your own reports.");
        }
        if (item.getStatus().equals("RETURNED")) {
            throw new IllegalArgumentException("Returned items cannot be edited.");
        }

        name = safeTrim(name);
        category = safeTrim(category);
        description = safeTrim(description);
        location = safeTrim(location);
        date = safeTrim(date);
        question = safeTrim(question);
        answer = safeTrim(answer);

        validateItemFields(item.getType(), name, category, description, location, date, question, answer);

        item.setName(name);
        item.setCategory(category);
        item.setDescription(description);
        item.setLocation(location);
        item.setDate(date);
        if (imagePath != null) {
            item.setImagePath(imagePath);
        }
        if (item.getType().equals("FOUND")) {
            item.setVerificationQuestion(question);
            item.setVerificationAnswer(answer);
        }
        saveData();
        return item;
    }

    public synchronized List<Item> searchItems(String keyword, String category, String location,
            String date, String type, String status) {
        keyword = safeTrim(keyword).toLowerCase();
        category = safeTrim(category);
        location = safeTrim(location).toLowerCase();
        date = safeTrim(date);
        type = safeTrim(type).toUpperCase();
        status = safeTrim(status).toUpperCase();

        List<Item> result = new ArrayList<>();
        for (Item item : items) {
            if (!keyword.isEmpty()) {
                boolean matchText = item.getName().toLowerCase().contains(keyword)
                        || item.getDescription().toLowerCase().contains(keyword);
                if (!matchText)
                    continue;
            }
            if (!category.isEmpty() && !category.equalsIgnoreCase("All")
                    && !item.getCategory().equalsIgnoreCase(category)) {
                continue;
            }
            if (!location.isEmpty() && !item.getLocation().toLowerCase().contains(location)) {
                continue;
            }
            if (!date.isEmpty() && !item.getDate().equals(date)) {
                continue;
            }
            if (!type.isEmpty() && !type.equals("ALL") && !item.getType().equals(type)) {
                continue;
            }
            if (!status.isEmpty() && !status.equals("ALL") && !item.getStatus().equals(status)) {
                continue;
            }
            result.add(item);
        }
        return result;
    }

    public synchronized List<Item> getItemsByUser(int userId) {
        List<Item> list = new ArrayList<>();
        for (Item item : items) {
            if (item.getUserId() == userId)
                list.add(item);
        }
        return list;
    }

    public synchronized Item findItemById(int id) {
        for (Item item : items) {
            if (item.getId() == id)
                return item;
        }
        return null;
    }

    // -------------------------------------------------------------------------
    // Lost-Found Matching (Top 5)
    // -------------------------------------------------------------------------

    public synchronized List<MatchEntry> findTopMatches(int lostItemId) {
        Item lost = findItemById(lostItemId);
        if (lost == null || !lost.getType().equals("LOST")) {
            throw new IllegalArgumentException("Matching is only available for LOST items.");
        }

        List<MatchEntry> matches = new ArrayList<>();
        for (Item found : items) {
            if (!found.getType().equals("FOUND") || !found.getStatus().equals("FOUND")) {
                continue;
            }
            int score = 0;
            List<String> reasons = new ArrayList<>();

            // 1. Category match (40 pts)
            if (lost.getCategory().equalsIgnoreCase(found.getCategory())) {
                score += 40;
                reasons.add("Same category");
            }

            // 2. Keyword overlap in name & description (up to 30 pts)
            Set<String> lostWords = extractWords(lost.getName() + " " + lost.getDescription());
            Set<String> foundWords = extractWords(found.getName() + " " + found.getDescription());
            int overlap = 0;
            for (String w : lostWords) {
                if (foundWords.contains(w))
                    overlap++;
            }
            if (overlap > 0) {
                int kwScore = Math.min(30, overlap * 10);
                score += kwScore;
                reasons.add(overlap + " keyword match(es)");
            }

            // 3. Location match (up to 20 pts)
            String locA = lost.getLocation().toLowerCase();
            String locB = found.getLocation().toLowerCase();
            if (locA.equals(locB) || locA.contains(locB) || locB.contains(locA)) {
                score += 20;
                reasons.add("Location match");
            }

            // 4. Date proximity (up to 10 pts)
            try {
                long days = Math.abs(ChronoUnit.DAYS.between(
                        LocalDate.parse(lost.getDate()), LocalDate.parse(found.getDate())));
                if (days <= 1) {
                    score += 10;
                    reasons.add(days == 0 ? "Same date" : "1 day apart");
                } else if (days <= 4) {
                    score += 5;
                    reasons.add(days + " days apart");
                }
            } catch (Exception ignored) {
                // Skip date score if invalid
            }

            if (score > 0) {
                matches.add(new MatchEntry(found, Math.min(100, score), String.join(", ", reasons)));
            }
        }

        matches.sort((a, b) -> Integer.compare(b.score, a.score));
        return matches.size() > 5 ? matches.subList(0, 5) : matches;
    }

    // -------------------------------------------------------------------------
    // Claims & Admin Workflow
    // -------------------------------------------------------------------------

    public synchronized Claim submitClaim(int itemId, User claimant, String answerGiven) {
        answerGiven = safeTrim(answerGiven);
        if (answerGiven.isEmpty()) {
            throw new IllegalArgumentException("Please answer the verification question.");
        }

        Item item = findItemById(itemId);
        if (item == null)
            throw new IllegalArgumentException("Item not found.");
        if (!item.getType().equals("FOUND") || !item.getStatus().equals("FOUND")) {
            throw new IllegalArgumentException("Only active FOUND items can be claimed.");
        }
        if (item.getUserId() == claimant.getId()) {
            throw new IllegalArgumentException("You cannot claim your own reported item.");
        }
        for (Claim c : claims) {
            if (c.getItemId() == itemId && c.getClaimantId() == claimant.getId()
                    && !c.getStatus().equals("REJECTED")) {
                throw new IllegalArgumentException("You already have an active claim for this item.");
            }
        }

        String expected = item.getVerificationAnswer().trim().toLowerCase();
        if (!answerGiven.toLowerCase().equals(expected)) {
            throw new IllegalArgumentException("Verification answer did not match. Please try again.");
        }

        String now = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"));
        Claim claim = new Claim(
                nextClaimId++, item.getId(), item.getName(), claimant.getId(),
                claimant.getName(), claimant.getEmail(), item.getVerificationQuestion(),
                item.getVerificationAnswer(), answerGiven, "PENDING", now);
        claims.add(0, claim);
        saveData();
        return claim;
    }

    public synchronized List<Claim> getClaimsByUser(int userId) {
        List<Claim> list = new ArrayList<>();
        for (Claim c : claims) {
            if (c.getClaimantId() == userId)
                list.add(c);
        }
        return list;
    }

    public synchronized List<Claim> getAllClaims() {
        return new ArrayList<>(claims);
    }

    public synchronized void approveClaim(int claimId, User admin) {
        requireAdmin(admin);
        Claim target = findClaimById(claimId);
        if (target == null)
            throw new IllegalArgumentException("Claim not found.");
        if (!target.getStatus().equals("PENDING")) {
            throw new IllegalArgumentException("Only PENDING claims can be approved.");
        }

        target.setStatus("APPROVED");
        Item item = findItemById(target.getItemId());
        if (item != null) {
            item.setStatus("CLAIMED");
        }
        for (Claim other : claims) {
            if (other.getItemId() == target.getItemId() && other.getId() != claimId
                    && other.getStatus().equals("PENDING")) {
                other.setStatus("REJECTED");
            }
        }
        saveData();
    }

    public synchronized void rejectClaim(int claimId, User admin) {
        requireAdmin(admin);
        Claim target = findClaimById(claimId);
        if (target == null)
            throw new IllegalArgumentException("Claim not found.");
        if (!target.getStatus().equals("PENDING")) {
            throw new IllegalArgumentException("Only PENDING claims can be rejected.");
        }
        target.setStatus("REJECTED");
        saveData();
    }

    public synchronized void markAsReturned(int itemId, User admin) {
        requireAdmin(admin);
        Item item = findItemById(itemId);
        if (item == null)
            throw new IllegalArgumentException("Item not found.");
        if (!item.getType().equals("FOUND")) {
            throw new IllegalArgumentException(
                    "Only FOUND items can be marked RETURNED. Mark matching LOST posts as RESOLVED.");
        }
        if (item.getStatus().equals("RETURNED")) {
            throw new IllegalArgumentException("Item is already marked RETURNED.");
        }
        item.setStatus("RETURNED");
        saveData();
    }

    public synchronized void markAsResolved(int itemId, User requester) {
        Item item = findItemById(itemId);
        if (item == null)
            throw new IllegalArgumentException("Item not found.");
        if (!item.getType().equals("LOST")) {
            throw new IllegalArgumentException("Only LOST reports can be marked RESOLVED.");
        }
        if (item.getUserId() != requester.getId() && !requester.getRole().equals("ADMIN")) {
            throw new IllegalArgumentException("Only the reporter or Admin can close this lost report.");
        }
        item.setStatus("RESOLVED");
        saveData();
    }

    public synchronized void deleteItem(int itemId, User admin) {
        requireAdmin(admin);
        items.removeIf(i -> i.getId() == itemId);
        claims.removeIf(c -> c.getItemId() == itemId);
        saveData();
    }

    public synchronized int getUserCount() {
        return users.size();
    }

    // -------------------------------------------------------------------------
    // Validation, Hashing, and File I/O Persistence
    // -------------------------------------------------------------------------

    private void validateItemFields(String type, String name, String category, String description,
            String location, String date, String question, String answer) {
        if (!type.equals("LOST") && !type.equals("FOUND")) {
            throw new IllegalArgumentException("Type must be LOST or FOUND.");
        }
        if (name.isEmpty())
            throw new IllegalArgumentException("Item name is required.");
        if (category.isEmpty())
            throw new IllegalArgumentException("Category is required.");
        if (description.isEmpty())
            throw new IllegalArgumentException("Description is required.");
        if (location.isEmpty())
            throw new IllegalArgumentException("Location is required.");
        try {
            LocalDate parsed = LocalDate.parse(date);
            if (parsed.isAfter(LocalDate.now())) {
                throw new IllegalArgumentException("Date cannot be in the future.");
            }
        } catch (IllegalArgumentException e) {
            throw e;
        } catch (Exception e) {
            throw new IllegalArgumentException("Date must be in YYYY-MM-DD format.");
        }
        if (type.equals("FOUND") && (question.isEmpty() || answer.isEmpty())) {
            throw new IllegalArgumentException("Verification question and answer are required for Found items.");
        }
    }

    private void requireAdmin(User user) {
        if (user == null || !user.getRole().equals("ADMIN")) {
            throw new IllegalArgumentException("Admin privileges required.");
        }
    }

    private Claim findClaimById(int id) {
        for (Claim c : claims) {
            if (c.getId() == id)
                return c;
        }
        return null;
    }

    private Set<String> extractWords(String text) {
        Set<String> words = new HashSet<>();
        for (String w : text.toLowerCase().split("[^a-z0-9]+")) {
            if (w.length() >= 3 && !STOP_WORDS.contains(w)) {
                words.add(w);
            }
        }
        return words;
    }

    private String safeTrim(String s) {
        return s == null ? "" : s.trim();
    }

    /** Hashes passwords using SHA-256 so plain text is never stored. */
    public static String hashPassword(String plain) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] bytes = md.digest(plain.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : bytes) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 not available", e);
        }
    }

    @SuppressWarnings("unchecked")
    private void loadData() {
        File file = new File(DATA_FILE);
        if (!file.exists()) {
            seedSampleData();
            saveData();
            return;
        }
        try (ObjectInputStream ois = new ObjectInputStream(new FileInputStream(file))) {
            users = (List<User>) ois.readObject();
            items = (List<Item>) ois.readObject();
            claims = (List<Claim>) ois.readObject();
            nextUserId = ois.readInt();
            nextItemId = ois.readInt();
            nextClaimId = ois.readInt();
        } catch (IOException | ClassNotFoundException e) {
            seedSampleData();
            saveData();
        }
    }

    private void saveData() {
        File file = new File(DATA_FILE);
        if (file.getParentFile() != null) {
            file.getParentFile().mkdirs();
        }
        try (ObjectOutputStream oos = new ObjectOutputStream(new FileOutputStream(file))) {
            oos.writeObject(users);
            oos.writeObject(items);
            oos.writeObject(claims);
            oos.writeInt(nextUserId);
            oos.writeInt(nextItemId);
            oos.writeInt(nextClaimId);
        } catch (IOException e) {
            System.err.println("Failed to save data file: " + e.getMessage());
        }
    }

    private void seedSampleData() {
        users.clear();
        items.clear();
        claims.clear();

        User admin = new User(nextUserId++, "Campus Admin", "admin@campus.edu",
                hashPassword("Campusadmin123"), "ADMIN", "ADM001", "9876543210");
        User student = new User(nextUserId++, "Aarav Sharma", "aarav@campus.edu",
                hashPassword("student123"), "STUDENT", "1CR22CS001", "9876501234");
        User faculty = new User(nextUserId++, "Dr. Priya Nair", "priya@campus.edu",
                hashPassword("faculty123"), "FACULTY", "EMP104", "9876505678");
        users.addAll(Arrays.asList(admin, student, faculty));

        String today = LocalDate.now().toString();
        String yesterday = LocalDate.now().minusDays(1).toString();
        String twoDaysAgo = LocalDate.now().minusDays(2).toString();
        String threeDaysAgo = LocalDate.now().minusDays(3).toString();

        items.add(new Item(nextItemId++, student.getId(), student.getName(), "LOST",
                "Student ID Card", "ID Cards & Documents",
                "College ID card with blue lanyard dropped near the sports ground.",
                "Sports Complex", today, "", "LOST", "", ""));

        items.add(new Item(nextItemId++, faculty.getId(), faculty.getName(), "FOUND",
                "Apple AirPods Case", "Electronics",
                "White wireless earbuds charging case found near cafeteria tables.",
                "Main Cafeteria", yesterday, "", "FOUND",
                "What sticker is inside the case lid?", "Green dinosaur sticker"));

        items.add(new Item(nextItemId++, faculty.getId(), faculty.getName(), "FOUND",
                "Casio fx-991EX Calculator", "Electronics",
                "Scientific calculator left on front desk after Data Structures lecture.",
                "Academic Block B", threeDaysAgo, "", "FOUND",
                "What initials are written on the back cover?", "A.S."));

        items.add(new Item(nextItemId++, student.getId(), student.getName(), "LOST",
                "Casio Scientific Calculator", "Electronics",
                "Black Casio fx-991EX calculator with initials A.S. on the back.",
                "Academic Block B - Room 204", threeDaysAgo, "", "LOST", "", ""));

        items.add(new Item(nextItemId++, faculty.getId(), faculty.getName(), "FOUND",
                "Navy Blue Laptop Backpack", "Bags",
                "Found a navy blue backpack near library reading hall with a metal keychain.",
                "Central Library - 2nd Floor", yesterday, "", "FOUND",
                "What is printed on the keychain on the front zip?", "Robotics Club"));

        items.add(new Item(nextItemId++, student.getId(), student.getName(), "LOST",
                "Blue Wildcraft Backpack", "Bags",
                "Navy blue Wildcraft laptop backpack with a silver keychain on the front zip.",
                "Central Library", twoDaysAgo, "", "LOST", "", ""));

        claims.add(new Claim(nextClaimId++, 3, "Casio fx-991EX Calculator",
                student.getId(), student.getName(), student.getEmail(),
                "What initials are written on the back cover?", "A.S.", "A.S.",
                "PENDING", LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"))));
    }
}
