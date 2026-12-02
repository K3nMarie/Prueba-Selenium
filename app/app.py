"""MyMind Web: version web didactica de MyMind (Swing) para pruebas con Selenium.

Mismo esquema SQLite que el original (tasks, moodtracker, journal) mas una
tabla `users` para el login. Las reglas de validacion implementan los criterios
de aceptacion/rechazo de las 5 historias de usuario.
"""
import calendar as pycal
import os
import sqlite3
from datetime import date, datetime
from functools import wraps

from flask import (Flask, flash, g, redirect, render_template, request,
                   session, url_for)
from werkzeug.security import check_password_hash, generate_password_hash

BASE_DIR = os.path.dirname(os.path.abspath(__file__))
DB_PATH = os.environ.get("MYMIND_DB", os.path.join(BASE_DIR, "mymind_web.db"))
TEST_MODE = os.environ.get("MYMIND_TEST_MODE") == "1"
SEED_USER = os.environ.get("MYMIND_USER", "estudiante")
SEED_PASS = os.environ.get("MYMIND_PASS", "MyMind2026!")

# Limites funcionales (los usan las pruebas de limites)
MAX_TASK_NAME = 100
MAX_JOURNAL_TITLE = 100
MAX_JOURNAL_CONTENT = 2000
MAX_USERNAME = 64
MAX_PASSWORD = 128
MIN_DATE, MAX_DATE = date(1900, 1, 1), date(2100, 12, 31)
MOODS = {"feliz": "Feliz", "triste": "Triste", "enojado": "Enojado"}
MONTHS_ES = ["Enero", "Febrero", "Marzo", "Abril", "Mayo", "Junio", "Julio",
             "Agosto", "Septiembre", "Octubre", "Noviembre", "Diciembre"]

app = Flask(__name__)
app.secret_key = os.environ.get("MYMIND_SECRET", "solo-para-desarrollo")
_db_fail = {"on": False}  # inyeccion de fallos (solo con MYMIND_TEST_MODE=1)

DB_ERROR = "No se pudo conectar con la base de datos"


# --------------------------------------------------------------- base de datos
def connect():
    conn = sqlite3.connect(DB_PATH)
    conn.row_factory = sqlite3.Row
    return conn


def get_db():
    if _db_fail["on"]:
        raise sqlite3.OperationalError("conexion a la base de datos simulada como caida")
    if "db" not in g:
        g.db = connect()
    return g.db


@app.teardown_appcontext
def close_db(_exc):
    db = g.pop("db", None)
    if db is not None:
        db.close()


def init_db():
    conn = connect()
    conn.executescript(
        """
        CREATE TABLE IF NOT EXISTS users (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            username TEXT NOT NULL UNIQUE,
            password_hash TEXT NOT NULL);
        CREATE TABLE IF NOT EXISTS tasks (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            user_id INTEGER NOT NULL,
            task_name TEXT NOT NULL,
            task_description TEXT,
            task_status TEXT NOT NULL DEFAULT 'pendiente',
            due_date TEXT NOT NULL);
        CREATE TABLE IF NOT EXISTS moodtracker (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            user_id INTEGER NOT NULL,
            mood_time TEXT NOT NULL,
            mood TEXT NOT NULL);
        CREATE TABLE IF NOT EXISTS journal (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            user_id INTEGER NOT NULL,
            title TEXT NOT NULL,
            content TEXT NOT NULL,
            entry_date TEXT NOT NULL);
        """
    )
    if conn.execute("SELECT COUNT(*) FROM users WHERE username = ?", (SEED_USER,)).fetchone()[0] == 0:
        conn.execute("INSERT INTO users (username, password_hash) VALUES (?, ?)",
                     (SEED_USER, generate_password_hash(SEED_PASS)))
    conn.commit()
    conn.close()


# --------------------------------------------------------------------- helpers
def parse_date(raw):
    """AAAA-MM-DD estricto y dentro de rango. Devuelve date o None."""
    raw = (raw or "").strip()
    if len(raw) != 10 or raw[4] != "-" or raw[7] != "-":
        return None
    try:
        d = date.fromisoformat(raw)
    except ValueError:
        return None
    return d if MIN_DATE <= d <= MAX_DATE else None


def login_required(view):
    @wraps(view)
    def wrapped(*args, **kwargs):
        if "user_id" not in session:
            flash("Debes iniciar sesión para continuar", "error")
            return redirect(url_for("login"))
        return view(*args, **kwargs)
    return wrapped


def query(sql, params=()):
    """SELECT que, ante un fallo de BD, avisa al usuario y devuelve None."""
    try:
        return get_db().execute(sql, params).fetchall()
    except sqlite3.Error:
        flash("No se pudo cargar la información: " + DB_ERROR.lower(), "error")
        return None


# ------------------------------------------------------------------------ auth
@app.route("/")
def index():
    return redirect(url_for("tasks" if "user_id" in session else "login"))


@app.route("/login", methods=["GET", "POST"])
def login():
    if request.method == "POST":
        username = request.form.get("username", "").strip()
        password = request.form.get("password", "")
        if not username or not password:
            flash("Usuario y contraseña son obligatorios", "error")
        elif len(username) > MAX_USERNAME:
            flash(f"El usuario no puede superar {MAX_USERNAME} caracteres", "error")
        elif len(password) > MAX_PASSWORD:
            flash(f"La contraseña no puede superar {MAX_PASSWORD} caracteres", "error")
        else:
            try:
                row = get_db().execute("SELECT id, password_hash FROM users WHERE username = ?",
                                       (username,)).fetchone()
            except sqlite3.Error:
                flash(DB_ERROR, "error")
                return render_template("login.html")
            if row and check_password_hash(row["password_hash"], password):
                session.clear()
                session["user_id"], session["username"] = row["id"], username
                return redirect(url_for("tasks"))
            flash("Usuario o contraseña incorrectos", "error")
    return render_template("login.html")


@app.route("/logout", methods=["POST"])
def logout():
    session.clear()
    flash("Sesión cerrada", "ok")
    return redirect(url_for("login"))


# ----------------------------------------------------------- HU1: tareas (CRUD)
@app.route("/tasks", methods=["GET", "POST"])
@login_required
def tasks():
    uid = session["user_id"]
    if request.method == "POST":
        name = request.form.get("name", "").strip()
        desc = request.form.get("description", "").strip()
        due_raw = request.form.get("due_date", "").strip()
        due = date.today() if due_raw == "" else parse_date(due_raw)
        error = None
        if not name:
            error = "El nombre de la tarea no puede estar vacío"
        elif len(name) > MAX_TASK_NAME:
            error = f"El nombre no puede superar {MAX_TASK_NAME} caracteres"
        elif due is None:
            error = "Fecha inválida (use AAAA-MM-DD entre 1900 y 2100)"
        if error is None:
            try:
                db = get_db()
                dup = db.execute(
                    "SELECT 1 FROM tasks WHERE user_id=? AND lower(task_name)=lower(?) "
                    "AND task_status='pendiente'", (uid, name)).fetchone()
                if dup:
                    error = "Ya existe una tarea pendiente con ese nombre"
                else:
                    db.execute("INSERT INTO tasks (user_id, task_name, task_description, task_status, due_date) "
                               "VALUES (?, ?, ?, 'pendiente', ?)", (uid, name, desc, due.isoformat()))
                    db.commit()
                    flash("Tarea creada", "ok")
            except sqlite3.Error:
                error = "No se pudo guardar la tarea: " + DB_ERROR.lower()
        if error:
            flash(error, "error")
        return redirect(url_for("tasks"))

    rows = query("SELECT id, task_name, task_description, task_status, due_date FROM tasks "
                 "WHERE user_id=? ORDER BY due_date, id", (uid,))
    return render_template("tasks.html", tasks=rows, today=date.today().isoformat())


def _modify_task(task_id, sql, ok_msg):
    try:
        db = get_db()
        cur = db.execute(sql, (task_id, session["user_id"]))
        db.commit()
        if cur.rowcount == 0:
            flash("La tarea no existe", "error")
        else:
            flash(ok_msg, "ok")
    except sqlite3.Error:
        flash("No se pudo modificar la tarea: " + DB_ERROR.lower(), "error")
    return redirect(url_for("tasks"))


@app.route("/tasks/<int:task_id>/complete", methods=["POST"])
@login_required
def complete_task(task_id):
    return _modify_task(task_id, "UPDATE tasks SET task_status='completada' WHERE id=? AND user_id=?",
                        "Tarea completada")


@app.route("/tasks/<int:task_id>/delete", methods=["POST"])
@login_required
def delete_task(task_id):
    return _modify_task(task_id, "DELETE FROM tasks WHERE id=? AND user_id=?", "Tarea eliminada")


# ------------------------------------------------------------ HU2: estado de ánimo
@app.route("/mood", methods=["GET", "POST"])
@login_required
def mood():
    uid = session["user_id"]
    if request.method == "POST":
        choice = request.form.get("mood")
        if not choice:
            flash("Selecciona un estado de ánimo", "error")
        elif choice not in MOODS:
            flash("Estado de ánimo inválido", "error")
        else:
            try:
                db = get_db()
                now = datetime.now().replace(microsecond=0).strftime("%Y-%m-%d %H:%M:%S")
                db.execute("INSERT INTO moodtracker (user_id, mood_time, mood) VALUES (?, ?, ?)",
                           (uid, now, choice))
                db.commit()
                flash("Estado de ánimo registrado", "ok")
            except sqlite3.Error:
                flash("No se pudo guardar el registro: " + DB_ERROR.lower(), "error")
        return redirect(url_for("mood"))
    rows = query("SELECT mood, mood_time FROM moodtracker WHERE user_id=? "
                 "ORDER BY mood_time DESC, id DESC", (uid,))
    return render_template("mood.html", entries=rows, moods=MOODS)


# ------------------------------------------------------------------ HU3: diario
def _validate_entry(title, content, date_raw):
    entry_date = parse_date(date_raw)
    if entry_date is None:
        return None, "Fecha inválida (use AAAA-MM-DD entre 1900 y 2100)"
    if not title:
        return None, "El título es obligatorio"
    if not content:
        return None, "El contenido no puede estar vacío"
    if len(title) > MAX_JOURNAL_TITLE:
        return None, f"El título no puede superar {MAX_JOURNAL_TITLE} caracteres"
    if len(content) > MAX_JOURNAL_CONTENT:
        return None, f"El contenido no puede superar {MAX_JOURNAL_CONTENT} caracteres"
    return entry_date, None


@app.route("/journal", methods=["GET", "POST"])
@login_required
def journal():
    uid = session["user_id"]
    form = {"id": "", "date": date.today().isoformat(), "title": "", "content": ""}
    edit_id = request.values.get("edit") or request.form.get("entry_id") or ""

    if request.method == "POST":
        form.update(id=edit_id, date=request.form.get("entry_date", "").strip(),
                    title=request.form.get("title", "").strip(),
                    content=request.form.get("content", "").strip())
        entry_date, error = _validate_entry(form["title"], form["content"], form["date"])
        if error:
            flash(error, "error")
        else:
            try:
                db = get_db()
                if edit_id:
                    cur = db.execute("UPDATE journal SET title=?, content=?, entry_date=? "
                                     "WHERE id=? AND user_id=?",
                                     (form["title"], form["content"], entry_date.isoformat(), edit_id, uid))
                    if cur.rowcount == 0:
                        db.rollback()
                        flash("La entrada no existe", "error")
                        error = True
                else:
                    db.execute("INSERT INTO journal (user_id, title, content, entry_date) VALUES (?, ?, ?, ?)",
                               (uid, form["title"], form["content"], entry_date.isoformat()))
                db.commit()
                if not error:
                    flash("Entrada guardada", "ok")
                    return redirect(url_for("journal"))
            except sqlite3.Error:
                flash("No se pudo guardar la entrada: " + DB_ERROR.lower(), "error")
    elif edit_id:
        rows = query("SELECT id, title, content, entry_date FROM journal WHERE id=? AND user_id=?",
                     (edit_id, uid))
        if rows:
            r = rows[0]
            form.update(id=str(r["id"]), date=r["entry_date"], title=r["title"], content=r["content"])
        elif rows is not None:
            flash("La entrada no existe", "error")

    entries = query("SELECT id, title, entry_date FROM journal WHERE user_id=? "
                    "ORDER BY entry_date DESC, id DESC", (uid,))
    return render_template("journal.html", entries=entries, form=form,
                           max_title=MAX_JOURNAL_TITLE, max_content=MAX_JOURNAL_CONTENT)


# --------------------------------------------------------- HU4: temporizador (JS)
@app.route("/timer")
@login_required
def timer():
    return render_template("timer.html")


# ------------------------------------------------------------- HU5: calendario
@app.route("/calendar")
@login_required
def calendar_view():
    uid = session["user_id"]
    today = date.today()
    selected, month_first = None, date(today.year, today.month, 1)

    day_raw = request.args.get("day")
    month_raw = request.args.get("month")
    if day_raw is not None:
        selected = parse_date(day_raw)
        if selected is None:
            flash("Fecha inválida (use AAAA-MM-DD entre 1900 y 2100)", "error")
        else:
            month_first = selected.replace(day=1)
    elif month_raw is not None:
        m = parse_date(month_raw + "-01") if len(month_raw) == 7 else None
        if m is None:
            flash("Mes inválido (use AAAA-MM)", "error")
        else:
            month_first = m

    last_day = pycal.monthrange(month_first.year, month_first.month)[1]
    month_last = month_first.replace(day=last_day)
    prev_m = None if month_first.year == MIN_DATE.year and month_first.month == 1 else (
        date(month_first.year - 1, 12, 1) if month_first.month == 1
        else month_first.replace(month=month_first.month - 1))
    next_m = None if month_first.year == MAX_DATE.year and month_first.month == 12 else (
        date(month_first.year + 1, 1, 1) if month_first.month == 12
        else month_first.replace(month=month_first.month + 1))

    tasks_rows = query("SELECT task_name, task_status, due_date FROM tasks WHERE user_id=? "
                       "AND due_date BETWEEN ? AND ? ORDER BY id",
                       (uid, month_first.isoformat(), month_last.isoformat()))
    journal_rows = query("SELECT title, entry_date FROM journal WHERE user_id=? "
                         "AND entry_date BETWEEN ? AND ? ORDER BY id",
                         (uid, month_first.isoformat(), month_last.isoformat()))
    load_ok = tasks_rows is not None and journal_rows is not None

    counts, activities = {}, []
    if load_ok:
        for r in tasks_rows:
            counts[r["due_date"]] = counts.get(r["due_date"], 0) + 1
            if selected and r["due_date"] == selected.isoformat():
                activities.append(f"Tarea: {r['task_name']} ({r['task_status']})")
        for r in journal_rows:
            counts[r["entry_date"]] = counts.get(r["entry_date"], 0) + 1
            if selected and r["entry_date"] == selected.isoformat():
                activities.append(f"Diario: {r['title']}")

    weeks = []
    if load_ok:
        for week in pycal.Calendar(firstweekday=0).monthdatescalendar(month_first.year, month_first.month):
            weeks.append([{"iso": d.isoformat(), "num": d.day, "count": counts.get(d.isoformat(), 0),
                           "selected": selected == d} if d.month == month_first.month else None
                          for d in week])

    return render_template(
        "calendar.html", load_ok=load_ok, weeks=weeks, selected=selected, activities=activities,
        month_key=month_first.strftime("%Y-%m"),
        month_title=f"{MONTHS_ES[month_first.month - 1]} {month_first.year}",
        prev_key=prev_m.strftime("%Y-%m") if prev_m else None,
        next_key=next_m.strftime("%Y-%m") if next_m else None)


# ------------------------------------------- soporte de pruebas (solo test mode)
if TEST_MODE:
    @app.route("/__test__/db-fail/<mode>")
    def test_db_fail(mode):
        _db_fail["on"] = mode == "on"
        return {"db_fail": _db_fail["on"]}

    @app.route("/__test__/reset")
    def test_reset():
        _db_fail["on"] = False
        conn = connect()
        for table in ("tasks", "moodtracker", "journal"):
            conn.execute(f"DELETE FROM {table}")
        conn.commit()
        conn.close()
        return {"reset": True}


init_db()

if __name__ == "__main__":
    app.run(host="127.0.0.1", port=int(os.environ.get("PORT", "5000")), debug=False)
