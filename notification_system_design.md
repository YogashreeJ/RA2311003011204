# Notification System Design

---

## Stage 1

### REST API Design — Campus Notification Platform

#### Core Actions the Platform Must Support
1. Retrieve all notifications for a logged-in student (paginated)
2. Retrieve only unread notifications
3. Read a single notification
4. Create/send a notification to a student
5. Mark a notification as read
6. Mark all notifications as read
7. Get unread notification count (for badge display)
8. Get a priority-ordered inbox (Stage 6)
9. Bulk-send a notification to many students (Notify All)
10. Get all students who received a Placement notification in the last 7 days

---

### REST Endpoints

#### 1. Get All Notifications for a Student
```
GET /api/v1/students/{studentId}/notifications
Authorization: Bearer <token>
Query Params:
  page     integer  default=0   — zero-indexed page number
  size     integer  default=20  — notifications per page
  type     string   optional    — filter by "Event"|"Result"|"Placement"
  isRead   boolean  optional    — filter by read status

Response 200:
{
  "studentId": 1042,
  "totalCount": 150,
  "unreadCount": 12,
  "page": 0,
  "size": 20,
  "notifications": [
    {
      "id": "d146095a-8d86-4a34-9eb0-3900a1457ebc",
      "type": "Result",
      "message": "mid-sem",
      "isRead": false,
      "createdAt": "2026-04-22T17:51:30"
    }
  ]
}
```

#### 2. Get Unread Notifications
```
GET /api/v1/students/{studentId}/notifications/unread
Authorization: Bearer <token>

Response 200:
{
  "studentId": 1042,
  "unreadCount": 12,
  "notifications": [ ... ]
}
```

#### 3. Get Unread Count
```
GET /api/v1/students/{studentId}/notifications/unread-count
Authorization: Bearer <token>

Response 200:
{
  "studentId": 1042,
  "unreadCount": 12
}
```

#### 4. Get Single Notification
```
GET /api/v1/students/{studentId}/notifications/{notificationId}
Authorization: Bearer <token>

Response 200:
{
  "id": "d146095a-8d86-4a34-9eb0-3900a1457ebc",
  "studentId": 1042,
  "type": "Result",
  "message": "mid-sem",
  "isRead": false,
  "createdAt": "2026-04-22T17:51:30"
}

Response 404:
{ "error": "Notification not found" }
```

#### 5. Create Notification (Admin/System)
```
POST /api/v1/students/{studentId}/notifications
Authorization: Bearer <token>
Content-Type: application/json

Request Body:
{
  "type": "Placement",
  "message": "CSX Corporation hiring drive on May 10th"
}

Response 201:
{
  "id": "new-uuid",
  "studentId": 1042,
  "type": "Placement",
  "message": "CSX Corporation hiring drive on May 10th",
  "isRead": false,
  "createdAt": "2026-05-02T10:00:00"
}
```

#### 6. Mark Notification as Read
```
PUT /api/v1/students/{studentId}/notifications/{notificationId}/read
Authorization: Bearer <token>

Response 200:
{ "success": true }

Response 404:
{ "error": "Notification not found" }
```

#### 7. Mark All Notifications as Read
```
PUT /api/v1/students/{studentId}/notifications/read-all
Authorization: Bearer <token>

Response 200:
{ "markedAsRead": 12 }
```

#### 8. Priority Inbox (Stage 6)
```
GET /api/v1/students/{studentId}/notifications/priority
Authorization: Bearer <token>
Query Params:
  topN   integer  optional  default=10  — can be 5, 10, 15, 20, etc.

Response 200:
{
  "studentId": 1042,
  "topN": 10,
  "notifications": [
    {
      "id": "...",
      "type": "Placement",
      "message": "Google hiring drive tomorrow",
      "isRead": false,
      "createdAt": "2026-05-02T09:00:00",
      "priorityScore": 395.8
    }
  ]
}
```

#### 9. Bulk Notify All Students (Stage 5)
```
POST /api/v1/notifications/notify-all
Authorization: Bearer <token>
Content-Type: application/json

Request Body:
{
  "studentIds": [1001, 1002, 1003],
  "type": "Placement",
  "message": "Campus placement season begins!"
}

Response 200:
{
  "dispatched": 3,
  "message": "Notifications persisted and dispatch queued"
}
```

#### 10. Get Students with Recent Placement Notification
```
GET /api/v1/notifications/placement-students
Authorization: Bearer <token>

Response 200:
{
  "count": 250,
  "studentIds": [1001, 1042, 1099, ...]
}
```

---

### Real-Time Mechanism

WebSocket endpoint using STOMP over SockJS:

**Connection URL:** `ws://host:8082/ws`

**Client subscribe to:** `/user/{studentId}/queue/notifications`

**Server pushes** a notification payload whenever a new notification is created for that student:
```json
{
  "id": "uuid",
  "type": "Placement",
  "message": "Google hiring drive tomorrow",
  "isRead": false,
  "createdAt": "2026-05-02T10:00:00"
}
```

**Headers for authentication:**
```
Authorization: Bearer <token>
```

---

## Stage 2

### Persistent Storage Choice: PostgreSQL

**Why PostgreSQL over alternatives:**

- **Structured data fits a relational model.** Notifications have a fixed schema (studentId, type, message, isRead, createdAt). There are no arbitrary or highly variable fields that would benefit from a document store.
- **ACID compliance.** The `notify-all` operation (Stage 5) must write 50,000 rows atomically. PostgreSQL transactions guarantee either all rows are written or none are, preventing partial state.
- **Mature index support.** Composite B-tree indexes on `(student_id, is_read, created_at)` directly serve the most common query (unread notifications per student, newest first) efficiently.
- **`notification_type` as an enum column** is natively supported.
- **Horizontal scaling** can be achieved with read replicas for read-heavy workloads (fetching notifications on page load).

NoSQL alternatives like MongoDB would work but offer no advantage here — the schema is stable, joins are simple (or absent), and ACID semantics are more important than flexible document structure.

---

### Database Schema

```sql
-- Enable UUID generation
CREATE EXTENSION IF NOT EXISTS "pgcrypto";

-- Notification type enum
CREATE TYPE notification_type AS ENUM ('Event', 'Result', 'Placement');

-- Main notifications table
CREATE TABLE notifications (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    student_id      BIGINT NOT NULL,
    notification_type notification_type NOT NULL,
    message         TEXT NOT NULL,
    is_read         BOOLEAN NOT NULL DEFAULT FALSE,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    external_id     VARCHAR(100) UNIQUE  -- idempotency key for sync from eval API
);

-- Composite index: primary query pattern (student + unread + recency)
CREATE INDEX idx_notifications_student_unread
    ON notifications (student_id, is_read, created_at DESC);

-- Index for type-based queries (Stage 3 placement query)
CREATE INDEX idx_notifications_type
    ON notifications (notification_type, created_at DESC);

-- Index for recency-only queries (admin dashboards)
CREATE INDEX idx_notifications_created_at
    ON notifications (created_at DESC);
```

---

### Problems as Data Volume Increases and Solutions

| Problem | Cause | Solution |
|---|---|---|
| Slow unread queries | Full table scan on 5M rows | Composite index `(student_id, is_read, created_at DESC)` |
| Table bloat from read notifications | Old `is_read=true` rows accumulate | Partition by `created_at` (monthly); archive rows older than 6 months to cold storage |
| Write bottleneck on `notify-all` | 50,000 single `INSERT` calls | `INSERT ... VALUES (batch)` or `COPY` command — batch inserts |
| Replication lag | Heavy write load | Async read replicas for GET endpoints; primary for writes only |
| Index write amplification | Many indexes slow INSERTs | Only maintain indexes on high-selectivity columns; drop rarely used indexes |
| Connection pool exhaustion | 50,000 concurrent notification pushes | Use PgBouncer connection pooler in front of PostgreSQL |

---

### SQL Queries Based on Stage 1 API

**Query 1: Fetch unread notifications for a student (Stage 1 GET unread)**
```sql
-- Uses idx_notifications_student_unread
SELECT id, notification_type, message, is_read, created_at
FROM notifications
WHERE student_id = $1
  AND is_read = false
ORDER BY created_at DESC
LIMIT 20 OFFSET $2;
```

**Query 2: Count unread notifications for badge**
```sql
SELECT COUNT(*) AS unread_count
FROM notifications
WHERE student_id = $1
  AND is_read = false;
```

**Query 3: Mark single notification as read**
```sql
UPDATE notifications
SET is_read = true
WHERE id = $1
  AND student_id = $2
  AND is_read = false;
```

**Query 4: Batch insert for notify-all**
```sql
INSERT INTO notifications (student_id, notification_type, message)
SELECT student_id, $1, $2
FROM UNNEST($3::BIGINT[]) AS student_id;
```

**Query 5: Students who received Placement in last 7 days (Stage 3)**
```sql
SELECT DISTINCT student_id
FROM notifications
WHERE notification_type = 'Placement'
  AND created_at >= NOW() - INTERVAL '7 days';
```

---

## Stage 3

### Analysis of the Slow Query

**Original query:**
```sql
SELECT * FROM notifications
WHERE studentID = 1042 AND isRead = false
ORDER BY createdAt DESC;
```

**Why this is slow with 50,000 students and 5,000,000 notifications:**

The table has no composite index on `(student_id, is_read, created_at)`. PostgreSQL performs a **sequential scan** of the entire 5,000,000-row table, then filters, then sorts. At ~5M rows this becomes extremely slow — likely several seconds per query.

**Is the query accurate?** Yes, logically correct. It returns unread notifications for student 1042 ordered by recency. The problem is purely performance.

**Fix — add a composite index:**
```sql
CREATE INDEX idx_notifications_student_unread
    ON notifications (student_id, is_read, created_at DESC);
```

With this index, the query does an **index range scan** — it seeks directly to student 1042's unread rows and reads them in sorted order. Cost drops from O(N) full scan to O(log N + k) where k = number of results returned.

**Estimated computation cost improvement:**
- Before index: ~500ms–3s (sequential scan of 5M rows)
- After index: ~1–5ms (index range scan, typically < 1000 rows per student)

---

### "Add indexes on every column" — Is This Good Advice?

**No. This is harmful advice.** Here is why:

- Every index is a separate B-tree that must be updated on every `INSERT`, `UPDATE`, and `DELETE`. With 50,000 students and frequent `notify-all` calls, write throughput degrades significantly.
- Indexes consume disk space. Indexing all columns on a 5M-row table could double or triple storage.
- The query planner may choose a suboptimal index if too many exist.
- Most columns (e.g., `message`, `external_id`) will never appear in a `WHERE` clause and gain nothing from indexing.

**Rule of thumb:** Index the columns that appear in `WHERE`, `ORDER BY`, and `JOIN` clauses of your most frequent, most expensive queries. Use `EXPLAIN ANALYZE` to validate.

---

### Optimised Query: Students with Placement Notification in Last 7 Days

```sql
-- Efficient: uses idx_notifications_type (notification_type, created_at DESC)
SELECT DISTINCT student_id
FROM notifications
WHERE notification_type = 'Placement'
  AND created_at >= NOW() - INTERVAL '7 days';
```

**Why this is efficient:**
- `notification_type` is an enum column with only 3 values. An index on `(notification_type, created_at DESC)` lets PostgreSQL seek directly to `Placement` rows within the last 7 days.
- `DISTINCT` on `student_id` removes duplicates (a student may have received multiple placement notifications).
- Without the index: O(N) scan. With the index: O(log N + k) where k = placement notifications in 7 days.

---

## Stage 4

### Problem: DB Overload on Every Page Load

**Root cause:** Every student page load triggers a `SELECT * FROM notifications WHERE student_id = ?`. With many concurrent students, this creates a thundering-herd on the database.

---

### Solutions and Trade-offs

#### Option 1: In-Memory Cache (e.g., Redis) — **Recommended**

Cache the per-student notification list with a short TTL (e.g., 30–60 seconds).

```
GET /students/1042/notifications
  → Cache HIT: return from Redis (< 1ms)
  → Cache MISS: query DB, store in Redis with TTL=30s, return result
```

**Trade-offs:**
- ✅ Drastically reduces DB load — cache hit rate typically 90%+ for active students
- ✅ Sub-millisecond response for cached data
- ⚠️ Stale data: student may not see a notification for up to 30 seconds after it arrives
- ⚠️ Cache invalidation complexity: must invalidate cache for `student_id` when a new notification is created or marked as read
- ⚠️ Extra infrastructure cost (Redis instance)

**Stale data mitigation:** Use WebSocket push (already implemented) for new notifications. The cache serves stale-but-acceptable read requests; real-time events bypass it.

#### Option 2: Read Replicas

Route all `GET /notifications` queries to a PostgreSQL read replica.

**Trade-offs:**
- ✅ Offloads reads from primary DB without changing application logic
- ✅ No stale-data risk beyond replication lag (~10–100ms typically)
- ⚠️ Does not reduce total DB queries — just spreads them
- ⚠️ Cost: additional DB instances

#### Option 3: Pagination + Lazy Loading

Instead of fetching all notifications on load, fetch only the first 20, and load more on scroll.

**Trade-offs:**
- ✅ Reduces data transferred per request significantly
- ✅ No extra infrastructure
- ⚠️ Does not help if every page load still queries DB (just smaller queries)
- ⚠️ User experience change required

#### Recommended Approach: Cache + Pagination + WebSocket

1. Paginate all endpoints (page size = 20).
2. Cache per-student notification pages in Redis (TTL 60s).
3. Invalidate cache key `notifications:student:{id}` on write.
4. Use WebSocket push for real-time new notification delivery (bypasses cache).
5. For unread counts (shown in badge), cache separately with a short TTL.

---

## Stage 5

### Analysis of the Original `notify_all` Implementation

```
function notify_all(student_ids: array, message: string):
  for student_id in student_ids:
    send_email(student_id, message)    # calls Email API
    save_to_db(student_id, message)    # DB insert
    push_to_student(student_id, msg)   # real-time notification
```

**Observed failure:** Email sent for 200 students, then halted midway.

**Problems with this implementation:**

1. **Email sent before DB write.** If `save_to_db` fails after `send_email` succeeds, the email is gone but there is no record in the DB. The notification effectively never happened from the platform's perspective.

2. **Sequential loop is slow.** For 50,000 students, each iteration involves a network call (email API) + a DB write. At even 10ms per iteration, this is 500 seconds — nearly 9 minutes.

3. **No idempotency.** If the process is restarted after 200 emails, it will resend those 200 emails. There is no way to know which students already received the email.

4. **No error handling.** A single email API failure halts the entire loop. The remaining 49,800 students receive nothing.

5. **Tight coupling.** Email sending and DB persistence are coupled in the same loop. If the email provider is slow, DB inserts are also delayed.

---

### Redesigned Implementation

**Principle: persist first, dispatch second, make everything retryable.**

```
function notify_all_v2(student_ids: array, type: string, message: string):

  // STEP 1: Batch insert ALL notifications to DB atomically.
  // This is the authoritative record of intent. If anything fails later,
  // we can replay from here. No external side-effects have happened yet.
  notification_ids = db.batch_insert(
    rows = [(sid, type, message, is_sent=false) for sid in student_ids]
  )
  // ✅ DB is now the source of truth for all 50,000 notifications.

  // STEP 2: Enqueue email jobs to a message broker (Kafka / SQS / RabbitMQ).
  // Each job carries the notification_id as an idempotency key.
  // The broker guarantees at-least-once delivery.
  message_broker.publish_batch(
    topic = "email-notifications",
    messages = [(notification_id, student_id, message) for each notification]
  )
  // ✅ Email workers consume from the queue asynchronously.
  // Failed sends are retried automatically (with backoff).
  // Duplicate sends are prevented by checking notification_id in the email worker.

  // STEP 3: Push WebSocket events to currently connected students.
  // Best-effort: students not connected receive the notification on next login.
  websocket_service.broadcast(student_ids, notification)
```

**Why this is reliable and fast:**

- The DB write (Step 1) is a single `INSERT ... SELECT FROM UNNEST(...)` — one round-trip for all 50,000 rows.
- Email dispatch is fully decoupled and async — notify_all returns immediately after DB write + enqueue.
- If the email service fails, jobs remain in the queue and are retried without re-running notify_all.
- Idempotency key (notification_id) prevents duplicate emails on retry.
- `is_sent` flag on the notification row allows auditing which emails were actually dispatched.

---

## Stage 6

### Priority Inbox Design

**Goal:** Display the top-N most important unread notifications for a student. N is configurable (default 10, can be 5, 10, 15, 20, etc.).

**Priority Score Formula:**

```
priority_score = type_weight + recency_score

type_weight:
  Placement → 300
  Result    → 200
  Event     → 100

recency_score = 100 × e^(−hours_old / 72)
  — A notification 0 hours old: recency = 100
  — A notification 72 hours old: recency ≈ 37
  — A notification 7 days old:  recency ≈ 7

Final score range: ~100 to ~400
```

**Rationale:**
- Type weight dominates: a Placement notification always outranks an Event of the same age.
- Recency provides tiebreaking within the same type and ensures very old notifications eventually fall out of the top-N naturally.
- Exponential decay reflects real urgency — a Placement notification from yesterday is far more actionable than one from a month ago.

**Example ranking:**
```
Placement (2h old)  → 300 + 97 = 397  ← #1
Placement (48h old) → 300 + 51 = 351  ← #2
Result    (1h old)  → 200 + 99 = 299  ← #3
Result    (5d old)  → 200 + 19 = 219  ← #4
Event     (30m old) → 100 + 100= 200  ← #5
```

**API endpoint:**
```
GET /api/v1/students/{studentId}/notifications/priority?topN=10
```

---

### Maintaining Top-N Efficiently as New Notifications Arrive

**Problem:** Recomputing priority scores for all notifications and re-sorting is O(N log N) every time a new notification arrives.

**Efficient approach — Min-Heap of size N:**

```
class PriorityInbox:
    heap = MinHeap(capacity=N)  # min-heap by priority_score

    function add_notification(notification):
        score = compute_priority_score(notification)
        if heap.size() < N:
            heap.push((score, notification))
        elif score > heap.peek().score:
            heap.pop()
            heap.push((score, notification))
        // else: notification doesn't make top-N, discard

    function get_top_n():
        return heap.sorted_descending()  // O(N log N) only at read time
```

**Complexity:** O(log N) per new notification insertion. O(N log N) only when the top-N list is read (infrequent).

**With 5,000,000 notifications and N=10:**
- Naive re-sort: O(5,000,000 × log 5,000,000) ≈ 110M operations on every page load
- Min-heap: O(log 10) = ~3 operations per new notification, O(10 log 10) ≈ 33 operations to read

In practice, the Spring Boot implementation queries the DB with a `ORDER BY CASE type ... END, created_at DESC LIMIT N` which leverages the database's own index and is efficient for the current scale. The min-heap approach is appropriate for an in-memory streaming scenario (e.g., Kafka consumer maintaining a live leaderboard).

---

### Handling Newly Arriving Notifications

When a new notification is created:
1. It is persisted to the DB (primary source of truth).
2. A WebSocket push delivers it to the student in real-time if connected.
3. The student's cached priority inbox (if cached in Redis) is **invalidated** so the next `GET /priority` fetches fresh results including the new notification.
4. The priority score is computed at read time (not stored) — this keeps the data model simple and avoids re-scoring all existing notifications when the scoring formula changes.
