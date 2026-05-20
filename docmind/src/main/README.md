# 🧠 DocMind — AI-Powered Document Q&A API

> Upload any PDF. Ask any question. Get answers grounded in your document — powered by AI.

![Java](https://img.shields.io/badge/Java-17-orange?style=flat-square&logo=openjdk)
![Spring Boot](https://img.shields.io/badge/Spring_Boot-3.2-brightgreen?style=flat-square&logo=springboot)
![MySQL](https://img.shields.io/badge/MySQL-8.0-blue?style=flat-square&logo=mysql)
![JWT](https://img.shields.io/badge/Auth-JWT-black?style=flat-square&logo=jsonwebtokens)
![AI](https://img.shields.io/badge/AI-Gemini_2.0_Flash-purple?style=flat-square&logo=google)
![License](https://img.shields.io/badge/License-MIT-green?style=flat-square)

---

## 📌 What is DocMind?

DocMind is a **production-ready REST API** that implements **RAG (Retrieval Augmented Generation)** — a technique used by enterprise AI products like ChatGPT Enterprise, Notion AI, and Google NotebookLM.

Users upload PDF documents via REST API. DocMind parses the PDF, splits it into overlapping text chunks, stores them in MySQL, and when a user asks a question — it retrieves only the relevant chunks and sends them as context to the AI. The result is **accurate, hallucination-free answers grounded in your document content**.

```
User uploads PDF → Text extracted → Split into chunks → Stored in MySQL
                                                              ↓
User asks question → Keywords extracted → Relevant chunks retrieved
                                                              ↓
                    Context + Question → AI → Grounded Answer ✅
```

---

## 🏗️ Tech Stack

| Layer | Technology |
|---|---|
| Language | Java 17 |
| Framework | Spring Boot 3.2 |
| AI Provider | Google Gemini 2.0 Flash (via OpenRouter) |
| Database | MySQL 8 |
| ORM | Spring Data JPA / Hibernate |
| Authentication | Spring Security + JWT (jjwt 0.11.5) |
| PDF Parsing | Apache PDFBox 3.0.1 |
| HTTP Client | Spring WebFlux WebClient |
| API Docs | Swagger UI (springdoc-openapi 2.3.0) |
| Build Tool | Maven |
| Utilities | Lombok |

---

## ✨ Features

- 🔐 **JWT Authentication** — stateless, secure, token-based auth with BCrypt password hashing
- 📄 **PDF Upload & Parsing** — extract text from any digital PDF using Apache PDFBox
- ✂️ **Intelligent Chunking** — 300-word chunks with 50-word overlap to preserve context at boundaries
- 🔍 **Keyword-Based Retrieval** — stop-word filtered keyword extraction + MySQL full-text search
- 🤖 **RAG Pipeline** — retrieves top-5 relevant chunks, builds a grounded prompt, calls Gemini API
- 💬 **General Chat** — chat with Gemini directly (no document context needed)
- 📚 **Document Management** — upload, list, and delete your documents
- 🛡️ **Global Exception Handling** — clean JSON error responses, no stack traces leaked
- 📖 **Swagger UI** — test all endpoints directly from browser with JWT auth support

---

## 🚀 Getting Started

### Prerequisites

- Java 17+
- Maven 3.8+
- MySQL 8.0+
- Gemini API key — free at [aistudio.google.com](https://aistudio.google.com/app/apikey)  
  *(or OpenRouter key at [openrouter.ai](https://openrouter.ai) for higher rate limits)*

### 1. Clone the repository

```bash
git clone https://github.com/YOUR_USERNAME/docmind.git
cd docmind
```

### 2. Create MySQL database

```sql
CREATE DATABASE docmind_db;
```

> Tables are auto-created by Hibernate on first run — no SQL scripts needed.

### 3. Configure `application.properties`

Open `src/main/resources/application.properties` and update:

```properties
# Database
spring.datasource.password=YOUR_MYSQL_PASSWORD

# AI (Gemini direct)
app.gemini.api-key=YOUR_GEMINI_API_KEY
app.gemini.model=gemini-2.0-flash
app.gemini.api-url=https://generativelanguage.googleapis.com/v1beta/models/

# OR use OpenRouter (recommended — higher free tier limits)
# app.gemini.api-key=YOUR_OPENROUTER_KEY
# app.gemini.model=google/gemini-2.0-flash-exp:free
# app.gemini.api-url=https://openrouter.ai/api/v1/
```

### 4. Run the application

```bash
mvn spring-boot:run
```

The API starts at `http://localhost:8080`  
Swagger UI available at `http://localhost:8080/swagger-ui`

---

## 📡 API Endpoints

### Public (no token required)

| Method | Endpoint | Description |
|---|---|---|
| `POST` | `/api/auth/register` | Register a new user, returns JWT token |
| `POST` | `/api/auth/login` | Login, returns JWT token |

### Protected (Bearer JWT token required)

| Method | Endpoint | Description |
|---|---|---|
| `POST` | `/api/documents/upload` | Upload a PDF (multipart/form-data, key: `file`) |
| `GET` | `/api/documents` | List all your uploaded documents |
| `DELETE` | `/api/documents/{id}` | Delete a document and all its chunks |
| `POST` | `/api/chat` | General Gemini chat (no document context) |
| `POST` | `/api/chat/ask/{documentId}` | Ask a question about a specific document (RAG) |

---

## 📝 Usage Examples

### Register & Login

```bash
# Register
curl -X POST http://localhost:8080/api/auth/register \
  -H "Content-Type: application/json" \
  -d '{"username": "mandeep", "password": "pass1234", "email": "m@example.com"}'

# Response
{ "token": "eyJhbGci...", "username": "mandeep", "message": "Registration successful." }
```

### Upload a PDF

```bash
curl -X POST http://localhost:8080/api/documents/upload \
  -H "Authorization: Bearer YOUR_TOKEN" \
  -F "file=@/path/to/report.pdf"

# Response
{ "documentId": 1, "fileName": "report.pdf", "totalChunks": 47, "message": "Document uploaded and processed successfully." }
```

### Ask a Question (RAG)

```bash
curl -X POST http://localhost:8080/api/chat/ask/1 \
  -H "Authorization: Bearer YOUR_TOKEN" \
  -H "Content-Type: application/json" \
  -d '{"question": "What was the total revenue in Q3?"}'

# Response
{ "answer": "According to the document, the total revenue in Q3 was ₹4.2 crore...", "model": "gemini-2.0-flash" }
```

---

## 🧠 How RAG Works (Deep Dive)

```
┌─────────────────────────────────────────────────────────────┐
│                    INDEXING PHASE (Upload)                    │
│                                                              │
│  PDF File → PDFBox Text Extraction → Raw Text String         │
│                      ↓                                       │
│           Split into 300-word chunks                         │
│           with 50-word overlap between chunks                │
│                      ↓                                       │
│           Save each chunk to MySQL (document_chunks table)   │
└─────────────────────────────────────────────────────────────┘

┌─────────────────────────────────────────────────────────────┐
│                  RETRIEVAL PHASE (Question)                   │
│                                                              │
│  User Question → Remove stop words → Extract top 5 keywords │
│                      ↓                                       │
│           MySQL LIKE search across all chunks                │
│           for this document                                  │
│                      ↓                                       │
│           Take top 5 most relevant chunks                    │
└─────────────────────────────────────────────────────────────┘

┌─────────────────────────────────────────────────────────────┐
│                  GENERATION PHASE (Answer)                   │
│                                                              │
│  Chunks + Question → Build grounded prompt                   │
│  "Answer ONLY from this context. Do not make things up."    │
│                      ↓                                       │
│           Send to Gemini API                                 │
│                      ↓                                       │
│           Return accurate, grounded answer ✅                │
└─────────────────────────────────────────────────────────────┘
```

---

## 🗄️ Database Schema

```sql
-- Users table
CREATE TABLE users (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    username VARCHAR(50) UNIQUE NOT NULL,
    password VARCHAR(255) NOT NULL,  -- BCrypt hashed
    email VARCHAR(100) UNIQUE NOT NULL
);

-- Documents table (PDF metadata)
CREATE TABLE documents (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    file_name VARCHAR(255) NOT NULL,
    file_path VARCHAR(500) NOT NULL,
    uploaded_by VARCHAR(50) NOT NULL,
    uploaded_at DATETIME,
    total_chunks INT
);

-- Document chunks (the actual text for RAG)
CREATE TABLE document_chunks (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    document_id BIGINT NOT NULL REFERENCES documents(id),
    content TEXT NOT NULL,
    chunk_index INT,
    page_number INT
);
```

---

## 📁 Project Structure

```
src/main/java/com/docmind/
├── DocmindApplication.java
├── config/
│   ├── JwtUtil.java                ← JWT create/verify (HMAC-SHA256)
│   ├── JwtAuthFilter.java          ← OncePerRequestFilter for JWT validation
│   ├── SecurityConfig.java         ← Spring Security + stateless session
│   ├── SwaggerConfig.java          ← OpenAPI 3.0 with JWT auth button
│   └── GlobalExceptionHandler.java ← @RestControllerAdvice error handling
├── controller/
│   ├── AuthController.java         ← /api/auth/**
│   ├── DocumentController.java     ← /api/documents/**
│   └── ChatController.java         ← /api/chat/**
├── model/
│   ├── User.java
│   ├── Document.java
│   └── DocumentChunk.java
├── repository/
│   ├── UserRepository.java
│   ├── DocumentRepository.java
│   └── DocumentChunkRepository.java  ← Custom @Query keyword search
├── service/
│   ├── GeminiService.java          ← WebClient + retry logic for AI calls
│   ├── DocumentService.java        ← PDF upload, PDFBox parsing, chunking
│   └── ChatService.java            ← Full RAG pipeline
└── dto/
    ├── AuthDtos.java
    └── AppDtos.java
```

---

## 🔒 Security

- All passwords hashed with **BCrypt** (salted, one-way)
- **JWT tokens** expire after 24 hours
- **Stateless authentication** — no server-side sessions
- JWT filter runs before every protected endpoint
- Users can only access their own documents (ownership check on every query)
- Global exception handler prevents internal details from leaking

---

## 🛣️ Roadmap

- [ ] **Vector embeddings** — replace keyword search with semantic similarity (pgvector / Pinecone)
- [ ] **Chat history** — pass previous Q&As in prompt for follow-up questions
- [ ] **Async PDF processing** — message queue (RabbitMQ) for large file uploads
- [ ] **Redis caching** — cache answers for identical question + document combinations
- [ ] **OCR support** — handle scanned PDFs using Tesseract
- [ ] **Role-based access** — ADMIN can upload, USER can only query
- [ ] **Docker support** — containerize for easy deployment
- [ ] **Deploy to Railway/Render** — public demo URL

---

## 🤝 Contributing

Pull requests are welcome. For major changes, please open an issue first to discuss what you would like to change.

---

## 📄 License

[MIT](LICENSE)

---

## 👨‍💻 Author

**Mandeep Pathak**  
[LinkedIn](https://linkedin.com/in/mandeeppathak) · [GitHub](https://github.com/mandeeppathak)

---

> Built with ☕ Java, 🌱 Spring Boot, and 🤖 Gemini AI
