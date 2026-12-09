# `SEC-LOG / 001` — Security Log & Triage Orchestrator

<p align="center">
  <img src="https://img.shields.io/badge/JAVA-21-ED8B00?style=for-the-badge&logo=openjdk&logoColor=white" alt="Java 21"/>
  <img src="https://img.shields.io/badge/PYTHON-3-3776AB?style=for-the-badge&logo=python&logoColor=white" alt="Python 3"/>
  <img src="https://img.shields.io/badge/TESTS-5%2F5%20PASS-22C55E?style=for-the-badge&logo=pytest&logoColor=white" alt="5 tests passed"/>
  <img src="https://img.shields.io/badge/DEPENDENCIES-ZERO-64748B?style=for-the-badge" alt="Zero dependencies"/>
</p>

<p align="center">
  <strong>RAW LOGS → ANALYSIS → TRIAGE → REPORT</strong>
  <br/>
  A lightweight security log processing system built around Java orchestration and Python analysis.
</p>

<p align="center">
  <a href="https://github.com/Anas-Abdullah-Sec">GITHUB PROFILE</a>
  &nbsp; • &nbsp;
  <a href="https://linkedin.com/in/anas2abdullah/">LINKEDIN</a>
</p>

---

## 01 / The Concept

Security log analysis is not just about detecting events. It also involves executing analysis tasks reliably, managing worker processes, handling failures, and producing consistent results.

**Security Log & Triage Orchestrator** explores that engineering problem through a modular Java and Python application.

Java acts as the control plane. It loads job definitions, schedules concurrent tasks, launches Python worker processes, enforces execution timeouts, retries failed jobs, and produces a consolidated report.

Python acts as the analysis engine. It reads log files, detects selected security-related events, extracts IPv4 addresses, and returns structured JSON.

The objective is simple:

> Turn independent log-analysis scripts into a coordinated, configurable, and failure-aware execution system.

## 02 / System at a Glance

```text
                    SEC-LOG / 001
               SECURITY TRIAGE PIPELINE

  INPUT                  PROCESSING              OUTPUT
  ─────                  ──────────              ──────

  Log Files ────────► Java Orchestrator ───────► JSON Results
                           │                         │
                           ▼                         ▼
                     Job Scheduler              Result Capture
                           │                         │
                           ▼                         ▼
                     Python Worker ──────────► Triage Report
                           │
                           ▼
                     Event Analysis
```

### Core capabilities

| Capability | Implementation |
|---|---|
| Job orchestration | Java |
| Concurrent execution | ExecutorService |
| Worker execution | ProcessBuilder |
| Execution timeout | Future timeout + process termination |
| Retry handling | Configurable retries + exponential backoff |
| Log analysis | Python rule-based detection |
| Data exchange | JSON over stdout |
| Error handling | Separate stdout and stderr capture |
| Reporting | Consolidated text report |
| Automated tests | Python unittest |

## 03 / Architecture

```mermaid
flowchart TB
    CONFIG["jobs.conf"]
    MAIN["Main.java<br/>Orchestration"]
    LOADER["JobLoader.java<br/>Configuration Validation"]
    EXECUTOR["ExecutorService<br/>Concurrent Scheduling"]
    RUNNER["WorkerRunner.java<br/>Process Lifecycle"]
    WORKER["triage_worker.py<br/>Analysis Engine"]
    LOGS["Authentication Log Files"]
    JSON["Structured JSON Output"]
    REPORT["ReportBuilder.java<br/>Report Generation"]
    OUTPUT["triage-report.txt"]

    CONFIG --> LOADER
    LOADER --> MAIN
    MAIN --> EXECUTOR
    EXECUTOR --> RUNNER
    RUNNER --> WORKER
    LOGS --> WORKER
    WORKER --> JSON
    JSON --> REPORT
    REPORT --> OUTPUT
```

### Component responsibilities

| Component | Responsibility |
|---|---|
| `Main.java` | Application entry point, execution coordination, timeout and retry workflow |
| `JobSpec.java` | Represents an individual analysis job |
| `JobLoader.java` | Reads and validates job configuration |
| `WorkerRunner.java` | Starts Python processes, captures output, manages termination |
| `ReportBuilder.java` | Produces the final job execution report |
| `triage_worker.py` | Performs log analysis and returns JSON |

## 04 / Engineering Decisions

### Why Java + Python?

The project separates orchestration from analysis.

- **Java** handles concurrency, execution lifecycle, process management, retries, and reporting.
- **Python** handles text processing, pattern matching, IP extraction, and JSON generation.

This separation keeps the worker focused on analysis while the orchestrator manages execution.

### Why subprocess communication?

The Python worker runs as an independent process through Java's `ProcessBuilder`.

Standard output carries the JSON result. Standard error carries failure information.

This keeps the communication contract simple without requiring a web server, message broker, or external service.

### Why concurrent execution?

Multiple configured jobs are submitted through Java's `ExecutorService`, allowing independent analysis tasks to run concurrently.

### Why timeout and retry handling?

A worker may fail, hang, or encounter a missing input file.

The orchestrator uses execution time limits, process termination, configurable retries, and exponential backoff to handle these situations.

## 05 / Detection Logic

The Python worker currently implements rule-based analysis.

| Signal | Detection |
|---|---|
| Failed login | Matches `FAILED LOGIN` |
| Warning | Matches `WARN` or `WARNING` |
| Error | Matches `ERROR` |
| IPv4 address | Extracts and validates IPv4 candidates |
| Repeated IP | Reports addresses observed at least twice |

**Important:** Repeated appearance is a triage heuristic, not proof of malicious activity. The system does not currently perform threat-intelligence enrichment or determine whether an IP is malicious.

## 06 / Example Analysis

Input: `sample-logs/auth_sample.log`

Example worker response:

```json
{
  "log_file": "sample-logs/auth_sample.log",
  "total_lines": 8,
  "signals": {
    "failed_login": 2,
    "warn": 2,
    "error": 3
  },
  "suspicious_ips": [
    {
      "ip": "198.51.100.23",
      "count": 3
    },
    {
      "ip": "192.0.2.10",
      "count": 2
    }
  ],
  "unique_ip_count": 3,
  "status": "ok"
}
```

The sample addresses belong to reserved documentation ranges and are not real threat indicators.

## 07 / Execution Evidence

The application was tested with two configured jobs.

<details>
<summary><strong>View execution report</strong></summary>

```text
SECURITY LOG TRIAGE REPORT

Job: auth_triage
Status: SUCCESS
Attempts: 1

Job: missing_log_test
Status: FAILED
Attempts: 2
Error: Worker exited with code 1:
       triage_worker: Log file does not exist

Totals: 1 succeeded, 1 failed
```

</details>

The first job successfully analyzes the sample authentication log. The second job intentionally references a missing file to demonstrate failure detection and retry behavior.

**Expected failure is part of the test scenario, not a successful analysis job.**

## 08 / Automated Testing

The Python worker has an automated test suite using the standard-library `unittest` framework.

| Test case | Result |
|---|---|
| IPv4 validation | PASS |
| Missing log handling | PASS |
| JSON serialization | PASS |
| Security signal detection | PASS |
| Repeated IP detection | PASS |

<p>
  <img src="https://img.shields.io/badge/UNIT%20TESTS-5%20PASSED-22C55E?style=for-the-badge" alt="Five unit tests passed"/>
</p>

Run the tests:

```cmd
py -m unittest discover -s tests -v
```

## 09 / Project Structure

```text
sec-log-orchestrator/
│
├── config/
│   └── jobs.conf
│
├── sample-logs/
│   └── auth_sample.log
│
├── workers/
│   └── triage_worker.py
│
├── src/
│   └── orchestrator/
│       ├── Main.java
│       ├── JobSpec.java
│       ├── JobLoader.java
│       ├── WorkerRunner.java
│       └── ReportBuilder.java
│
├── tests/
│   └── test_triage_worker.py
│
├── reports/
│   └── .gitkeep
│
├── .gitignore
└── README.md
```

## 10 / Run Locally

### Requirements

- JDK 21 or later
- Python 3
- Git

No third-party Python packages or Java libraries are required.

### Clone

```bash
git clone https://github.com/Anas-Abdullah-Sec/sec-log-orchestrator.git
cd sec-log-orchestrator
```

### Compile

Windows CMD:

```cmd
javac -d out src\orchestrator\*.java
```

### Execute

```cmd
java -Dpython.executable=python -cp out orchestrator.Main
```

If Python is not available through PATH, pass the full Python executable path:

```cmd
java "-Dpython.executable=C:\Path\To\python.exe" -cp out orchestrator.Main
```

### Run tests

```cmd
py -m unittest discover -s tests -v
```

### Job configuration

File: `config/jobs.conf`

Format:

```text
job_name|log_file_path|timeout_seconds|max_retries
```

Example:

```text
auth_triage|sample-logs/auth_sample.log|10|2
missing_log_test|sample-logs/does_not_exist.log|5|1
```

## 11 / Scope & Limitations

This is a security log triage and orchestration project, not a complete SIEM platform.

Current limitations:

- Detection is rule-based.
- Repeated IP addresses are not independently verified as malicious.
- No threat-intelligence integration.
- No persistent event database.
- No web dashboard.
- No automated incident response.
- Automated tests currently focus on the Python worker.

These limitations define the current implementation scope and provide clear directions for future engineering work.

## 12 / Roadmap

- [x] Java-based job orchestration
- [x] Python log-analysis worker
- [x] Concurrent job execution
- [x] Worker timeout and termination handling
- [x] Configurable retry handling
- [x] Exponential backoff
- [x] Structured JSON worker output
- [x] Execution report generation
- [x] Python automated unit tests
- [ ] Java automated test suite
- [ ] Configurable detection rules
- [ ] Additional log source support
- [ ] Threat-intelligence enrichment
- [ ] Web-based monitoring interface

## 13 / About the Developer

**Anas Abdullah**

Cybersecurity Enthusiast | Blue Teaming | Security Automation | Java & Python

I build practical projects that explore cybersecurity operations, automation, and software engineering.

<p align="center">
  <a href="https://github.com/Anas-Abdullah-Sec">
    <img src="https://img.shields.io/badge/GitHub-ANAS%20ABDULLAH-181717?style=for-the-badge&logo=github" alt="GitHub Profile"/>
  </a>
  <a href="https://linkedin.com/in/anas2abdullah/">
    <img src="https://img.shields.io/badge/LinkedIn-CONNECT-0A66C2?style=for-the-badge&logo=linkedin" alt="LinkedIn Profile"/>
  </a>
</p>

---

<p align="center">
  <strong>ENGINEERED TO ANALYZE. DESIGNED TO ORCHESTRATE.</strong>
  <br/>
  <sub>SEC-LOG / 001 — A Java + Python Security Automation Project</sub>
</p>