# Online Reservation System

A Java Swing + SQLite (JDBC) train ticket reservation and cancellation app.

## Features
- Login screen
- Ticket booking form with auto-populated train names (try `12951`, `12002`, `12627`, `11013`, `12301`)
- Auto-generated PNR stored in SQLite (`reservations.db`)
- Ticket cancellation by PNR with confirmation dialog

## Default Login
- Username: `admin`
- Password: `admin123`

## How to Run
Requires `sqlite-jdbc` jar in `../lib/sqlite-jdbc.jar` (or download from Maven Central):
```bash
javac OnlineReservationSystem.java
java -cp ".:../lib/sqlite-jdbc.jar" OnlineReservationSystem
```
