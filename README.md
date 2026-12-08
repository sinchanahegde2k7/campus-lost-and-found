# Campus Lost and Found System (Lightweight Java Web App)

A lightweight, syllabus-friendly **Java 17** micro-project using **zero external frameworks** — built purely with core Java OOP, Collections, Exception Handling, File I/O Serialization, and Java's built-in `HttpServer`, paired with a modern browser UI.

---

## Java Files 

```text
src/main/java/com/campus/lostfound/
├── Main.java               # Entry point (starts server on PORT or 8080 & opens browser)
├── User.java               # User model (Student / Faculty / Admin, Serializable)
├── Item.java               # Lost & Found item model (Serializable)
├── Claim.java              # Verification claim model (Serializable)
├── LostFoundManager.java   # Business logic, SHA-256 hashing, File I/O, Top-5 matching
└── WebServer.java          # Built-in Java HttpServer serving API + web UI
```

Frontend assets live in `src/main/resources/web/` (`index.html`, `style.css`, `app.js`).

---

## Core Java Concepts Used 
- **Classes, Objects & Encapsulation:** `User`, `Item`, `Claim` with private fields, constructors, getters/setters.
- **Collections:** `ArrayList`, `HashMap`, `HashSet`, `ConcurrentHashMap`.
- **String Handling:** Keyword tokenization (`split`, `toLowerCase`, `contains`) for search & Top-5 Lost–Found matching.
- **Exception Handling:** `try-catch` validation and friendly error responses.
- **File Handling (I/O):** `ObjectOutputStream` / `ObjectInputStream` persisting data to `data/campus_data.ser` (zero database setup required!).
- **Networking / Built-in HTTP Server:** `com.sun.net.httpserver.HttpServer` (included in JDK 17).

---

## How to Run Locally

### Option A: IntelliJ IDEA / VS Code
1. Open the folder `c:\Users\SINCHANA\Downloads\LOSTANDFOUND`.
2. Run [Main.java](src/main/java/com/campus/lostfound/Main.java).
3. Your browser opens automatically at **`http://localhost:8080`** (or open it manually in Chrome/Edge).

### Option B: Command Line (Pure JDK 17, No Maven Needed)
```powershell
mkdir out
javac --release 17 -d out src\main\java\com\campus\lostfound\*.java
java -cp out com.campus.lostfound.Main
```


