# Digital Library Management System

A web-based library management system built with Java (`com.sun.net.httpserver.HttpServer`), SQLite (JDBC), and HTML/CSS.

## Features
- Admin module: add/edit/delete books, view issued books, manage members, mark fines as paid, view user queries
- User module: register/login, browse and search books by title/author/category, issue/return books, automatic overdue fine calculation (Rs. 5/day), advance booking, contact/query form

## Default Accounts
- Admin: `admin` / `admin123`
- User: `student` / `student123`

## How to Run
Requires `sqlite-jdbc` jar in `../lib/sqlite-jdbc.jar`:
```bash
javac LibraryServer.java
java -cp ".:../lib/sqlite-jdbc.jar" LibraryServer
```
Then open `http://localhost:8080` in your browser.
