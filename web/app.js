'use strict';
const app = document.getElementById('app');
const nav = document.getElementById('nav');
let me = null;
let tab = 'lessons';

const esc = v => String(v ?? '').replace(/[&<>"']/g, c => ({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[c]));

async function api(path, body) {
  const res = await fetch('/api/' + path, body === undefined ? {} : {
    method: 'POST', headers: {'Content-Type': 'application/json'}, body: JSON.stringify(body)
  });
  const data = await res.json();
  if (!res.ok) {
    if (res.status === 401 && me) { me = null; render(); }
    throw new Error(data.error);
  }
  return data;
}

function toast(msg) {
  const t = document.getElementById('toast');
  t.textContent = msg;
  t.classList.add('show');
  clearTimeout(toast.timer);
  toast.timer = setTimeout(() => t.classList.remove('show'), 3000);
}

function confetti() {
  if (matchMedia('(prefers-reduced-motion: reduce)').matches) return;
  const c = document.getElementById('confetti'), g = c.getContext('2d');
  c.width = innerWidth; c.height = innerHeight;
  const bits = Array.from({length: 160}, () => ({x: Math.random() * c.width, y: -Math.random() * c.height,
    s: 4 + Math.random() * 7, v: 3 + Math.random() * 4, h: Math.random() * 360}));
  let frames = 0;
  (function draw() {
    g.clearRect(0, 0, c.width, c.height);
    if (++frames > 200) return;
    for (const b of bits) { b.y += b.v; b.x += Math.sin((b.y + b.h) / 40); g.fillStyle = `hsl(${b.h},85%,60%)`; g.fillRect(b.x, b.y, b.s, b.s * .6); }
    requestAnimationFrame(draw);
  })();
}

const theme = t => { document.documentElement.dataset.theme = t; try { localStorage.setItem('theme', t); } catch (e) {} };
try { theme(localStorage.getItem('theme') || 'light'); } catch (e) { theme('light'); }

function drawNav(page) {
  if (!me) { nav.innerHTML = ''; return; }
  const links = [['home', 'Dashboard'], ['courses', 'Courses'], ['board', 'Leaderboard']];
  if (me.role !== 'STUDENT') links.push(['create', 'New course']);
  if (me.role === 'ADMIN') links.push(['admin', 'Admin']);
  nav.innerHTML = `<a class="logo" href="#home">◆ LearnSphere</a>` +
    links.map(([k, v]) => `<a class="link ${page === k ? 'on' : ''}" href="#${k}">${v}</a>`).join('') +
    `<button class="btn ghost small" data-act="theme" aria-label="Toggle dark mode">🌓</button>
     <button class="btn ghost small" data-act="logout">Sign out</button>`;
}

// ---------- pages ----------
function authPage(register) {
  app.innerHTML = `<div class="auth">
    <section class="hero"><h1>Learn anything.<br>Level up every day.</h1>
      <p>Courses, quizzes, XP, badges and verifiable certificates in one place.</p>
      <p class="muted">◆ LearnSphere Learning Management System</p></section>
    <section class="card">
      <h2 style="margin-top:0">${register ? 'Create your account' : 'Welcome back'}</h2>
      <form data-form="${register ? 'register' : 'login'}">
        ${register ? '<input name="name" placeholder="Full name" required maxlength="60">' : ''}
        <input name="email" type="email" placeholder="Email" required>
        <input name="password" type="password" placeholder="Password" required minlength="6">
        ${register ? '<select name="role"><option value="STUDENT">I am a student</option><option value="INSTRUCTOR">I am an instructor</option></select>' : ''}
        <button class="btn" style="width:100%">${register ? 'Sign up' : 'Sign in'}</button>
      </form>
      <p class="muted" style="margin:14px 0">${register ? 'Have an account? <a href="#login"><b>Sign in</b></a>' : 'New here? <a href="#register"><b>Create an account</b></a>'}</p>
      ${register ? '' : `<p class="muted">Try a demo account:</p><div class="row">
        ${(['localhost','127.0.0.1'].includes(location.hostname)
          ? [['student','student123','Student'],['teacher','teach123','Instructor'],['admin','admin123','Admin']]
          : [['student','student123','Student']])
          .map(([u,p,l]) => `<button class="btn ghost small" data-act="demo" data-email="${u}@lms.com" data-pass="${p}">${l}</button>`).join('')}</div>`}
    </section></div>`;
}

const card = c => `<article class="card course">
  <div class="cover g${c.id % 4}">${esc(c.icon)}</div>
  <div class="body">
    <div class="row between"><span class="tag">${esc(c.category)}</span><span class="muted">${esc(c.level)}</span></div>
    <h3>${esc(c.title)}</h3>
    <p class="muted">${esc(c.description)}</p>
    <p class="muted">👤 ${esc(c.instructor)}<br>📘 ${c.lessonCount} lessons · ⏱ ${c.minutes} min · 👥 ${c.students} · ⭐ ${c.ratingCount ? c.rating : 'New'}</p>
    ${c.enrolled ? `<div class="bar"><i style="width:${c.progress}%"></i></div><p class="muted">${c.progress}% complete ${c.certificate ? '· 🎓 Certified' : ''}</p>` : ''}
    <a class="btn" href="#course/${c.id}">${c.enrolled ? 'Continue' : c.canManage ? 'Manage' : 'View course'}</a>
  </div></article>`;

async function homePage() {
  const [profile, courses] = await Promise.all([api('me'), api('courses')]);
  me = profile;
  const student = me.role === 'STUDENT';
  const mine = courses.filter(c => student ? c.enrolled : c.canManage);
  app.innerHTML = `<section class="hero"><div>
      <h1>Hello, ${esc(me.name)} 👋</h1>
      <p class="muted">${student ? 'Pick up where you left off.' : 'Manage your courses and follow your students.'}</p></div>
      ${student ? `<div class="ring" style="--p:${me.levelProgress}"><div>Level ${me.level}<br><small>${me.xp} XP</small></div></div>` : ''}</section>
    ${student ? `<div class="stats">
      <div class="card stat"><b>${mine.length}</b>Courses joined</div>
      <div class="card stat"><b>${me.lessonsDone}</b>Lessons completed</div>
      <div class="card stat"><b>${me.certificates}</b>Certificates</div>
      <div class="card stat"><b>${me.badges.filter(b => b.earned).length}/${me.badges.length}</b>Badges</div></div>` : ''}
    <h2>${student ? 'My learning' : 'My courses'}</h2>
    ${mine.length ? `<div class="grid">${mine.map(card).join('')}</div>`
      : `<div class="card">Nothing here yet. <a href="#${student ? 'courses' : 'create'}"><b>${student ? 'Browse courses' : 'Create a course'} →</b></a></div>`}
    ${student ? `<h2>Badges</h2><div class="grid" style="grid-template-columns:repeat(auto-fill,minmax(160px,1fr))">
      ${me.badges.map(b => `<div class="card badge ${b.earned ? '' : 'locked'}"><span>${b.icon}</span><b>${b.name}</b><p class="muted">${b.how}</p></div>`).join('')}</div>` : ''}`;
}

async function coursesPage() {
  const courses = await api('courses');
  const cats = [...new Set(courses.map(c => c.category))];
  app.innerHTML = `<h1>Explore courses</h1>
    <div class="row" style="margin:16px 0">
      <input id="search" placeholder="🔍 Search courses" style="flex:2;min-width:200px;margin:0" aria-label="Search courses">
      <select id="cat" style="flex:1;min-width:150px;margin:0" aria-label="Category"><option value="">All categories</option>${cats.map(c => `<option>${esc(c)}</option>`).join('')}</select>
    </div><div class="grid" id="list"></div>`;
  const search = document.getElementById('search'), cat = document.getElementById('cat');
  const show = () => {
    const q = search.value.toLowerCase();
    const found = courses.filter(c => (!cat.value || c.category === cat.value) && (c.title + c.description).toLowerCase().includes(q));
    document.getElementById('list').innerHTML = found.map(card).join('') || '<p class="muted">No courses match your search.</p>';
  };
  search.oninput = cat.onchange = show;
  show();
}

async function coursePage(id) {
  const c = await api('courses/' + id);
  const open = c.enrolled || c.canManage;
  const tabs = [['lessons', 'Lessons'], ['quiz', 'Quiz'], ['talk', 'Discussion']];
  if (c.canManage) tabs.push(['manage', 'Manage']);
  if (!tabs.some(t => t[0] === tab)) tab = 'lessons';
  app.innerHTML = `<section class="hero"><div style="flex:1;min-width:260px">
      <span class="tag" style="background:#fff;color:#4a2fc0">${esc(c.category)} · ${esc(c.level)}</span>
      <h1>${esc(c.icon)} ${esc(c.title)}</h1><p>${esc(c.description)}</p>
      <p class="muted">${esc(c.instructor)} · ${c.students} students · ⭐ ${c.ratingCount ? c.rating + ' (' + c.ratingCount + ')' : 'New'}</p></div>
      ${c.enrolled ? `<div class="ring" style="--p:${c.progress}"><div>${c.progress}%</div></div>`
        : me.role === 'STUDENT' ? `<button class="btn" style="background:#fff;color:#4a2fc0" data-act="enroll" data-id="${c.id}">Enrol for free</button>` : ''}</section>
    ${c.certificate ? `<div class="card row between" style="margin-top:18px"><b>🎓 You have earned a certificate for this course.</b><a class="btn" href="#cert/${esc(c.certificate)}">View certificate</a></div>` : ''}
    <div class="tabs">${tabs.map(([k, v]) => `<button class="btn small ${tab === k ? '' : 'ghost'}" data-act="tab" data-tab="${k}">${v}</button>`).join('')}</div>
    <div id="panel"></div>`;
  const panel = document.getElementById('panel');

  if (tab === 'lessons') {
    const next = c.lessons.find(l => !l.done);
    panel.innerHTML = c.lessons.map((l, i) => `<details class="card lesson" ${open && next && next.id === l.id ? 'open' : ''}>
        <summary>${l.done ? '✅' : open ? '▶️' : '🔒'} ${i + 1}. ${esc(l.title)} <span class="muted">· ${l.minutes} min</span></summary>
        ${open ? `<pre>${esc(l.content)}</pre>${c.enrolled && !l.done ? `<button class="btn small" data-act="done" data-id="${c.id}" data-lesson="${l.id}">Mark as complete (+20 XP)</button>` : ''}`
          : '<p class="muted">Enrol to read this lesson.</p>'}</details>`).join('') || '<div class="card">No lessons yet.</div>';
  } else if (tab === 'quiz') {
    panel.innerHTML = !open ? '<div class="card">Enrol to take the quiz.</div>'
      : !c.quiz.length ? '<div class="card">No quiz yet.</div>'
      : `<p class="muted" style="margin-bottom:12px">Pass mark 60%. ${c.bestScore >= 0 ? `Best score ${c.bestScore}% in ${c.attempts} attempt(s).` : 'Finish all lessons and pass to earn a certificate.'}</p>
        <form data-form="quiz" data-id="${c.id}">${c.quiz.map((q, i) => `<fieldset class="card q"><b>${i + 1}. ${esc(q.text)}</b>
          ${q.options.map((o, j) => `<label class="opt"><input type="radio" name="q${i}" value="${j}" required>${esc(o)}</label>`).join('')}</fieldset>`).join('')}
          ${c.enrolled ? '<button class="btn">Submit answers</button>' : '<p class="muted">Preview only. Students submit here.</p>'}<p id="result" style="margin-top:14px"></p></form>`;
  } else if (tab === 'talk') {
    panel.innerHTML = `${c.enrolled ? `<div class="card stars" style="margin-bottom:14px">Rate this course:
        ${[1,2,3,4,5].map(n => `<button data-act="rate" data-id="${c.id}" data-stars="${n}" class="${n <= c.myRating ? 'on' : ''}" aria-label="${n} stars">★</button>`).join('')}</div>` : ''}
      ${c.posts.map(p => `<div class="card lesson"><b>${esc(p.name)}</b> ${p.role !== 'STUDENT' ? '<span class="tag">Instructor</span>' : ''} <span class="muted">${esc(p.date)}</span><p>${esc(p.text)}</p></div>`).join('') || '<p class="muted">No messages yet.</p>'}
      ${open ? `<form data-form="post" data-id="${c.id}"><textarea name="text" rows="3" placeholder="Ask a question or share a tip" required maxlength="1000"></textarea><button class="btn">Post</button></form>` : ''}`;
  } else {
    panel.innerHTML = `<h2>Students</h2><div class="card scroll"><table><tr><th>Name</th><th>Email</th><th>Progress</th><th>Best quiz</th><th>Certificate</th></tr>
      ${c.roster.map(s => `<tr><td>${esc(s.name)}</td><td>${esc(s.email)}</td><td>${s.progress}%</td><td>${s.score < 0 ? '-' : s.score + '%'}</td><td>${s.certified ? '🎓' : '-'}</td></tr>`).join('')}</table></div>
      <div class="grid" style="margin-top:20px">
      <form class="card" data-form="lesson" data-id="${c.id}"><h3>Add a lesson</h3><br>
        <input name="title" placeholder="Lesson title" required maxlength="100"><textarea name="content" rows="6" placeholder="Lesson content" required></textarea>
        <input name="minutes" type="number" min="1" max="600" value="10" aria-label="Minutes"><button class="btn">Add lesson</button></form>
      <form class="card" data-form="question" data-id="${c.id}"><h3>Add a quiz question</h3><br>
        <input name="text" placeholder="Question" required maxlength="300">
        ${[0,1,2,3].map(i => `<input name="o${i}" placeholder="Option ${i + 1}${i > 1 ? ' (optional)' : ''}" ${i < 2 ? 'required' : ''}>`).join('')}
        <select name="answer" aria-label="Correct option">${[0,1,2,3].map(i => `<option value="${i}">Correct: option ${i + 1}</option>`).join('')}</select>
        <button class="btn">Add question</button></form></div>
      <p style="margin-top:20px"><button class="btn ghost" data-act="delete" data-id="${c.id}">🗑 Delete course</button></p>`;
  }
}

async function boardPage() {
  const rows = await api('leaderboard');
  app.innerHTML = `<h1>🏆 Leaderboard</h1><p class="muted">Earn XP by enrolling (+10), finishing lessons (+20) and passing quizzes (+100).</p>
    <div class="card scroll" style="margin-top:16px"><table><tr><th>Rank</th><th>Student</th><th>Level</th><th>XP</th></tr>
    ${rows.map((u, i) => `<tr class="${u.id === me.id ? 'me' : ''}"><td>${['🥇','🥈','🥉'][i] || i + 1}</td><td>${esc(u.name)}</td><td>${u.level}</td><td>${u.xp}</td></tr>`).join('')}</table></div>`;
}

function createPage() {
  app.innerHTML = `<h1>Create a course</h1><form class="card" data-form="create" style="max-width:600px;margin-top:16px">
    <input name="title" placeholder="Course title" required maxlength="80">
    <input name="category" placeholder="Category, e.g. Programming" required maxlength="40">
    <select name="level" aria-label="Level"><option>Beginner</option><option>Intermediate</option><option>Advanced</option></select>
    <textarea name="description" rows="3" placeholder="Short description" required maxlength="500"></textarea>
    <select name="icon" aria-label="Icon">${['📘','💻','☕','🧠','🎨','📊','🔐','🚀'].map(i => `<option>${i}</option>`).join('')}</select>
    <button class="btn">Create course</button></form>`;
}

async function adminPage() {
  const r = await api('admin');
  const cats = Object.entries(r.byCategory), max = Math.max(1, ...cats.map(c => c[1]));
  app.innerHTML = `<h1>Admin panel</h1><div class="stats">
    ${[['users','Users'],['courses','Courses'],['enrollments','Enrolments'],['certificates','Certificates']].map(([k, v]) => `<div class="card stat"><b>${r[k]}</b>${v}</div>`).join('')}</div>
    <h2>Enrolments by category</h2><div class="card">${cats.map(([k, n]) => `<div style="margin-bottom:12px"><div class="row between"><span>${esc(k)}</span><b>${n}</b></div><div class="bar"><i style="width:${n * 100 / max}%"></i></div></div>`).join('')}</div>
    <h2>Users</h2><div class="card scroll"><table><tr><th>Name</th><th>Email</th><th>Role</th><th>Status</th><th></th></tr>
    ${r.people.map(u => `<tr><td>${esc(u.name)}</td><td>${esc(u.email)}</td><td>${u.role}</td><td>${u.active ? 'Active' : 'Disabled'}</td>
      <td>${u.id === me.id ? '' : `<button class="btn ghost small" data-act="toggle" data-id="${u.id}">${u.active ? 'Disable' : 'Enable'}</button>`}</td></tr>`).join('')}</table></div>`;
}

async function certPage(code) {
  const c = await api('verify/' + encodeURIComponent(code));
  app.innerHTML = `<div class="cert"><h1>Certificate of Completion</h1><p class="muted">LearnSphere Learning Management System</p>
    <p style="margin-top:28px">This certifies that</p><div class="who">${esc(c.student)}</div>
    <p>has successfully completed</p><h2>${esc(c.course)}</h2>
    <p>${c.score >= 0 ? 'Quiz score: ' + c.score + '% · ' : ''}Date: ${esc(c.date)}</p>
    <p style="margin-top:30px">Instructor: <b>${esc(c.instructor)}</b></p><p class="muted">Verification code: ${esc(c.code)}</p></div>
    <p class="noprint" style="text-align:center;margin-top:18px"><button class="btn" data-act="print">Print / Save as PDF</button> <a class="btn ghost" href="#home">Back</a></p>`;
}

// ---------- routing and events ----------
async function render() {
  const [page, arg] = (location.hash.slice(1) || 'home').split('/');
  try {
    if (page === 'cert') { drawNav(page); return await certPage(arg); }
    if (!me) { try { me = await api('me'); } catch (e) { drawNav(); return authPage(page === 'register'); } }
    drawNav(page);
    if (page === 'courses') await coursesPage();
    else if (page === 'course') await coursePage(arg);
    else if (page === 'board') await boardPage();
    else if (page === 'create' && me.role !== 'STUDENT') createPage();
    else if (page === 'admin' && me.role === 'ADMIN') await adminPage();
    else await homePage();
  } catch (e) { toast(e.message); }
}

async function signIn(path, body) {
  me = await api(path, body);
  if (location.hash === '#home') await render(); else location.hash = 'home';
  toast('Welcome, ' + me.name);
}

document.addEventListener('click', async e => {
  const b = e.target.closest('[data-act]');
  if (!b) return;
  const {act, id} = b.dataset;
  try {
    if (act === 'theme') theme(document.documentElement.dataset.theme === 'dark' ? 'light' : 'dark');
    else if (act === 'print') print();
    else if (act === 'demo') await signIn('login', {email: b.dataset.email, password: b.dataset.pass});
    else if (act === 'logout') { await api('logout', {}); me = null; location.hash = 'login'; await render(); }
    else if (act === 'tab') { tab = b.dataset.tab; await render(); }
    else if (act === 'enroll') { await api(`courses/${id}/enroll`, {}); toast('Enrolled! +10 XP'); await render(); }
    else if (act === 'done') {
      const r = await api(`courses/${id}/complete`, {lessonId: Number(b.dataset.lesson)});
      if (r.certificate) { confetti(); toast('🎓 Certificate earned!'); } else toast('Lesson complete! +20 XP');
      await render();
    } else if (act === 'rate') { await api(`courses/${id}/rate`, {stars: Number(b.dataset.stars)}); toast('Thanks for rating'); await render(); }
    else if (act === 'delete' && confirm('Delete this course and all its enrolments?')) { await api(`courses/${id}/delete`, {}); location.hash = 'home'; }
    else if (act === 'toggle') { await api(`admin/users/${id}`, {}); await render(); }
  } catch (err) { toast(err.message); }
});

document.addEventListener('submit', async e => {
  e.preventDefault();
  const form = e.target, {form: kind, id} = form.dataset;
  const data = Object.fromEntries(new FormData(form));
  try {
    if (kind === 'login' || kind === 'register') await signIn(kind, data);
    else if (kind === 'create') { const r = await api('courses', data); tab = 'manage'; location.hash = 'course/' + r.id; }
    else if (kind === 'quiz') {
      const cards = form.querySelectorAll('.q');
      const r = await api(`courses/${id}/quiz`, {answers: [...cards].map((_, i) => Number(data['q' + i]))});
      cards.forEach((c, i) => { c.classList.remove('right', 'wrong'); c.classList.add(r.review[i].correct ? 'right' : 'wrong'); });
      document.getElementById('result').innerHTML = `<b>You scored ${r.score}%. ${r.passed ? 'Passed 🎉' : 'Not yet. Review the lessons and try again.'}</b>` +
        (r.certificate ? ' <a class="btn small" href="#course/' + Number(id) + '" data-act="tab" data-tab="lessons">Get certificate</a>' : '');
      if (r.passed) confetti();
    } else {
      if (kind === 'lesson') data.minutes = Number(data.minutes) || 10;
      if (kind === 'question') { data.options = [data.o0, data.o1, data.o2, data.o3].filter(x => x.trim()); data.answer = Number(data.answer); }
      await api(`courses/${id}/${kind}`, data);
      toast('Saved');
      await render();
    }
  } catch (err) { toast(err.message); }
});

addEventListener('hashchange', () => { if (!location.hash.startsWith('#course/')) tab = 'lessons'; render(); });
render();
