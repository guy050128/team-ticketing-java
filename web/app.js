const API = './api/v1';
const $ = (selector) => document.querySelector(selector);
const state = { token: sessionStorage.getItem('ticketing_token'), teams: [], projects: [], teamId: null, projectId: null, view: 'overview', page: 0, size: 10, status: '' };
const statusLabels = { OPEN: '待开始', IN_PROGRESS: '进行中', BLOCKED: '已阻塞', DONE: '已完成', CANCELLED: '已取消' };
const priorityLabels = { LOW: '低', NORMAL: '普通', HIGH: '高', URGENT: '紧急' };
const transitions = { OPEN: ['IN_PROGRESS', 'CANCELLED'], IN_PROGRESS: ['OPEN', 'BLOCKED', 'DONE', 'CANCELLED'], BLOCKED: ['IN_PROGRESS', 'CANCELLED'], DONE: [], CANCELLED: [] };
let toastTimer;

function escapeHtml(value) { return String(value ?? '').replace(/[&<>"']/g, character => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' })[character]); }
function dateText(value) { return value ? new Date(value).toLocaleString('zh-CN', { dateStyle: 'medium', timeStyle: 'short' }) : '未设置'; }
function dateInput(value) { if (!value) return ''; const d = new Date(value); return new Date(d.getTime() - d.getTimezoneOffset() * 60000).toISOString().slice(0, 16); }
function toast(message, error = false) { const element = $('#toast'); element.textContent = message; element.className = `toast show${error ? ' error' : ''}`; clearTimeout(toastTimer); toastTimer = setTimeout(() => element.className = 'toast', 3500); }
function readEmail(token) { try { const payload = token.split('.')[1].replace(/-/g, '+').replace(/_/g, '/'); return JSON.parse(atob(payload)).email || '我的账户'; } catch { return '我的账户'; } }
async function api(method, path, data) {
  const options = { method, headers: { 'Content-Type': 'application/json' } };
  if (state.token) options.headers.Authorization = `Bearer ${state.token}`;
  if (data !== undefined) options.body = JSON.stringify(data);
  let response;
  try { response = await fetch(`${API}${path}`, options); } catch { throw new Error('网络连接失败，请稍后重试'); }
  if (response.status === 401 && !path.startsWith('/auth/')) { logout(false); throw new Error('登录已过期，请重新登录'); }
  const result = await response.json().catch(() => null);
  if (!response.ok) {
    const reasons = { 400: '请检查输入内容', 403: '当前账户没有此操作权限', 404: '资源不存在或无权访问', 409: '操作冲突，请刷新后重试', 500: '服务器暂时无法处理请求' };
    throw new Error(result?.message || reasons[response.status] || `请求失败 (${response.status})`);
  }
  return result;
}
function handleError(error) { toast(error.message || '操作失败', true); }
function setAuthMode(mode) { const register = mode === 'register'; $('#register-tab').classList.toggle('active', register); $('#login-tab').classList.toggle('active', !register); $('#name-field').classList.toggle('hidden', !register); $('#display-name').required = register; $('#password').autocomplete = register ? 'new-password' : 'current-password'; $('#auth-submit').innerHTML = register ? '创建账号 <span>↗</span>' : '登录工作台 <span>↗</span>'; $('#auth-form').dataset.mode = mode; }
function logout(showToast = true) { sessionStorage.removeItem('ticketing_token'); state.token = null; state.teams = []; state.projects = []; $('#workspace').classList.add('hidden'); $('#auth-screen').classList.remove('hidden'); if (showToast) toast('已退出登录'); }
async function authenticate(event) {
  event.preventDefault(); const form = $('#auth-form'); const register = form.dataset.mode === 'register'; const button = $('#auth-submit'); button.disabled = true;
  try {
    const payload = { email: $('#email').value.trim(), password: $('#password').value };
    if (register) payload.displayName = $('#display-name').value.trim();
    const result = await api('POST', register ? '/auth/register' : '/auth/login', payload);
    state.token = result.accessToken; sessionStorage.setItem('ticketing_token', state.token); $('#password').value = '';
    await enterWorkspace(); toast(register ? '账号已创建，欢迎加入工作台' : '欢迎回来');
  } catch (error) { handleError(error); } finally { button.disabled = false; }
}
async function enterWorkspace() {
  $('#auth-screen').classList.add('hidden'); $('#workspace').classList.remove('hidden'); $('#user-email').textContent = readEmail(state.token);
  try { await loadTeams(); await loadNotificationsCount(); await renderView(); } catch (error) { handleError(error); }
}
async function loadTeams() {
  state.teams = await api('GET', '/teams');
  if (!state.teams.some(team => team.id === state.teamId)) state.teamId = state.teams[0]?.id ?? null;
  $('#team-select').innerHTML = state.teams.map(team => `<option value="${Number(team.id)}">${escapeHtml(team.name)}</option>`).join('');
  if (state.teamId) $('#team-select').value = state.teamId;
  await loadProjects();
}
async function loadProjects() {
  state.projects = state.teamId ? await api('GET', `/teams/${state.teamId}/projects`) : [];
  if (!state.projects.some(project => project.id === state.projectId)) state.projectId = state.projects[0]?.id ?? null;
  $('#project-select').innerHTML = state.projects.length ? state.projects.map(project => `<option value="${Number(project.id)}">${escapeHtml(project.name)}</option>`).join('') : '<option value="">暂无项目</option>';
  if (state.projectId) $('#project-select').value = state.projectId;
  updateProjectActions();
}
function updateProjectActions() {
  const role = state.teams.find(team => team.id === state.teamId)?.role;
  const canManage = role === 'OWNER' || role === 'ADMIN';
  $('#new-project').classList.toggle('hidden', !canManage);
  $('#edit-project').classList.toggle('hidden', !canManage || !state.projectId);
  $('#delete-project').classList.toggle('hidden', !canManage || !state.projectId);
}
async function loadNotificationsCount() { try { const inbox = await api('GET', '/notifications?page=0&size=1'); $('#nav-unread').textContent = inbox.unread; $('#nav-unread').classList.toggle('hidden', !inbox.unread); } catch { /* inbox can be refreshed from its page */ } }
function setView(view) { state.view = view; state.page = 0; $('.sidebar').classList.remove('open'); renderView().catch(handleError); }
function selectNav() { document.querySelectorAll('.nav-item').forEach(item => item.classList.toggle('active', item.dataset.view === state.view)); }
function heading(title, subtitle, actionLabel) { $('#page-title').textContent = title; $('#page-subtitle').textContent = subtitle; $('#breadcrumb-current').textContent = title; $('#primary-action').textContent = actionLabel || '＋ 新建工单'; $('#primary-action').classList.toggle('hidden', !actionLabel); $('#project-bar').classList.toggle('hidden', state.view === 'notifications' || state.view === 'members'); selectNav(); }
function empty(message, icon = '◇') { return `<div class="empty"><span class="empty-icon">${icon}</span>${escapeHtml(message)}</div>`; }
function badge(status) { return `<span class="badge ${escapeHtml(status.toLowerCase())}">${escapeHtml(statusLabels[status] || status)}</span>`; }
function ticketTable(items) {
  if (!items.length) return empty('这里还没有工单，创建第一条任务吧', '▤');
  return `<div class="table-wrap"><table><thead><tr><th>工单</th><th>状态</th><th>优先级</th><th>负责人</th><th>截止时间</th></tr></thead><tbody>${items.map(ticket => `<tr class="table-row" data-ticket="${Number(ticket.id)}"><td><strong>${escapeHtml(ticket.title)}</strong><br><small>#${Number(ticket.id)}</small></td><td>${badge(ticket.status)}</td><td><span class="priority ${escapeHtml(ticket.priority.toLowerCase())}"><i></i>${escapeHtml(priorityLabels[ticket.priority])}</span></td><td>${ticket.assigneeId ? `成员 #${Number(ticket.assigneeId)}` : '未指派'}</td><td>${escapeHtml(dateText(ticket.dueAt))}</td></tr>`).join('')}</tbody></table></div>`;
}
function bars(counts, labels, total) { return Object.entries(labels).map(([key, label]) => `<div class="bar-row"><span>${escapeHtml(label)}</span><div class="bar-track"><div class="bar-fill" style="width:${total ? Math.min(100, Number(counts[key] || 0) / total * 100) : 0}%"></div></div><b>${Number(counts[key] || 0)}</b></div>`).join(''); }
async function renderOverview() {
  heading('工作概览', '掌握团队任务的最新状态。', state.projectId ? '＋ 新建工单' : null);
  if (!state.projectId) { $('#page-content').innerHTML = `<div class="panel">${empty('还没有项目，请由团队管理员创建', '◫')}</div>`; return; }
  const [stats, tickets] = await Promise.all([api('GET', `/projects/${state.projectId}/stats`), api('GET', `/projects/${state.projectId}/tickets?page=0&size=5`)]);
  const cards = [['工单总数', stats.total, '项目中的所有任务', '▤'], ['进行中', stats.byStatus.IN_PROGRESS, '正在推进的任务', '↗'], ['已完成', stats.byStatus.DONE, '已交付的任务', '✓'], ['已逾期', stats.overdue, '需要关注的任务', '!']];
  $('#page-content').innerHTML = `<div class="stats-grid">${cards.map(([label, value, hint, icon], index) => `<div class="stat-card ${index === 3 ? 'warning' : ''}"><span class="stat-icon">${icon}</span><div class="label">${label}</div><div class="value">${Number(value)}</div><div class="hint">${hint}</div></div>`).join('')}</div><div class="panel"><div class="panel-head"><div><h3>最近工单</h3><p>项目中的最新任务</p></div><button id="see-all" class="text-button" type="button">查看全部 →</button></div>${ticketTable(tickets.items)}</div><div class="mini-grid"><div class="panel distribution"><h3>状态分布</h3>${bars(stats.byStatus, statusLabels, stats.total)}</div><div class="panel distribution"><h3>优先级分布</h3>${bars(stats.byPriority, priorityLabels, stats.total)}</div></div>`;
}
async function renderTickets() {
  heading('工单列表', '查看和推进项目中的每一项任务。', state.projectId ? '＋ 新建工单' : null);
  if (!state.projectId) { $('#page-content').innerHTML = `<div class="panel">${empty('请先创建项目', '◫')}</div>`; return; }
  const query = `?page=${state.page}&size=${state.size}${state.status ? `&status=${state.status}` : ''}`;
  const result = await api('GET', `/projects/${state.projectId}/tickets${query}`);
  $('#page-content').innerHTML = `<div class="toolbar"><select id="status-filter" aria-label="按状态筛选"><option value="">全部状态</option>${Object.entries(statusLabels).map(([key, value]) => `<option value="${key}" ${state.status === key ? 'selected' : ''}>${value}</option>`).join('')}</select><span class="spacer"></span><span class="footer-note">共 ${Number(result.total)} 条工单</span></div><div class="panel">${ticketTable(result.items)}<div class="pagination"><button id="prev-page" type="button" ${state.page === 0 ? 'disabled' : ''}>上一页</button>第 ${state.page + 1} 页<button id="next-page" type="button" ${(state.page + 1) * state.size >= result.total ? 'disabled' : ''}>下一页</button></div></div>`;
}
async function renderNotifications() {
  heading('我的通知', '与我有关的工单变化。', null);
  const inbox = await api('GET', '/notifications?page=0&size=50');
  $('#nav-unread').textContent = inbox.unread; $('#nav-unread').classList.toggle('hidden', !inbox.unread);
  $('#page-content').innerHTML = `<div class="panel"><div class="panel-head"><div><h3>消息收件箱</h3><p>${Number(inbox.unread)} 条未读消息</p></div></div>${inbox.items.length ? inbox.items.map(item => `<div class="notification ${item.readAt ? '' : 'unseen'}"><span class="notif-dot">◉</span><div><strong>${item.type === 'ASSIGNED' ? '你被指派了工单' : '工单状态发生变化'}</strong><p>${escapeHtml(item.actorName)} · ${escapeHtml(item.ticketTitle)}</p><small>${escapeHtml(dateText(item.createdAt))}</small></div>${item.readAt ? '' : `<button class="text-button" data-read="${Number(item.id)}" type="button">标记已读</button>`}</div>`).join('') : empty('暂无通知', '◉')}</div>`;
}
async function renderMembers() {
  heading('团队成员', '和团队成员一起完成项目。', '＋ 添加成员');
  if (!state.teamId) { $('#page-content').innerHTML = `<div class="panel">${empty('没有可用团队')}</div>`; return; }
  const members = await api('GET', `/teams/${state.teamId}/members`);
  $('#page-content').innerHTML = `<div class="panel"><div class="panel-head"><div><h3>成员名单</h3><p>团队共 ${members.length} 位成员</p></div></div>${members.map(member => `<div class="member-row"><span class="avatar">${escapeHtml(member.displayName.slice(0, 1))}</span><div class="info"><strong>${escapeHtml(member.displayName)}</strong><small>${escapeHtml(member.email)}</small></div><span class="role">${escapeHtml(member.role)}</span></div>`).join('')}</div><p class="footer-note">被添加的成员需要先注册账号。只有 OWNER 或 ADMIN 可以添加成员和创建项目。</p>`;
}
async function renderView() { if (!state.token) return; if (state.view === 'overview') await renderOverview(); else if (state.view === 'tickets') await renderTickets(); else if (state.view === 'notifications') await renderNotifications(); else await renderMembers(); }
function openModal(title, content) { $('#modal-title').textContent = title; $('#modal-body').innerHTML = content; $('#modal-backdrop').classList.remove('hidden'); }
function closeModal() { $('#modal-backdrop').classList.add('hidden'); $('#modal-body').innerHTML = ''; }
function formButtons(label = '保存') { return `<div class="form-actions"><button class="button button-outline" type="button" id="cancel-modal">取消</button><button class="button button-primary" type="submit">${label}</button></div>`; }
function ticketForm(ticket) {
  const edit = Boolean(ticket);
  openModal(edit ? '编辑工单' : '新建工单', `<form id="ticket-form" class="form-grid"><label>标题<input name="title" required maxlength="200" placeholder="写下需要完成的任务" value="${escapeHtml(ticket?.title || '')}"></label><label>描述<textarea name="description" maxlength="10000" placeholder="补充任务背景和验收要求">${escapeHtml(ticket?.description || '')}</textarea></label><div class="form-two"><label>优先级<select name="priority">${Object.entries(priorityLabels).map(([key, value]) => `<option value="${key}" ${ticket?.priority === key ? 'selected' : ''}>${value}</option>`).join('')}</select></label><label>截止时间<input name="dueAt" type="datetime-local" value="${escapeHtml(dateInput(ticket?.dueAt))}"></label></div>${formButtons(edit ? '保存修改' : '创建工单')}</form>`);
  $('#ticket-form').addEventListener('submit', async event => {
    event.preventDefault(); const form = event.currentTarget; const data = new FormData(form);
    const payload = { title: data.get('title').trim(), description: data.get('description').trim(), priority: data.get('priority'), dueAt: data.get('dueAt') ? new Date(data.get('dueAt')).toISOString() : null };
    try { await api(edit ? 'PUT' : 'POST', `/projects/${state.projectId}/tickets${edit ? `/${ticket.id}` : ''}`, payload); closeModal(); toast(edit ? '工单已更新' : '工单已创建'); await renderView(); } catch (error) { handleError(error); }
  });
}
function projectForm(project) {
  const edit = Boolean(project);
  openModal(edit ? '编辑项目' : '新建项目', `<form id="project-form" class="form-grid"><label>项目名称<input name="name" required maxlength="140" placeholder="例如：订单系统" value="${escapeHtml(project?.name || '')}"></label><label>项目描述<textarea name="description" maxlength="1000" placeholder="这个项目要完成什么？">${escapeHtml(project?.description || '')}</textarea></label>${formButtons(edit ? '保存修改' : '创建项目')}</form>`);
  $('#project-form').addEventListener('submit', async event => {
    event.preventDefault(); const data = new FormData(event.currentTarget);
    try {
      const result = await api(edit ? 'PUT' : 'POST', `/teams/${state.teamId}/projects${edit ? `/${project.id}` : ''}`, { name: data.get('name').trim(), description: data.get('description').trim() });
      state.projectId = result.id; await loadProjects(); closeModal(); toast(edit ? '项目已更新' : '项目已创建'); await renderView();
    } catch (error) { handleError(error); }
  });
}
async function deleteProject() {
  const project = state.projects.find(item => item.id === state.projectId);
  if (!project || !window.confirm(`确定删除项目“${project.name}”吗？项目内的工单、通知和操作记录也会永久删除。`)) return;
  try {
    await api('DELETE', `/teams/${state.teamId}/projects/${project.id}`);
    state.projectId = null; state.page = 0; await loadProjects(); await renderView(); await loadNotificationsCount(); toast('项目已删除');
  } catch (error) { handleError(error); }
}
function memberForm() {
  openModal('添加团队成员', `<form id="member-form" class="form-grid"><label>已注册用户的邮箱<input name="email" type="email" required placeholder="member@example.com"></label><label>团队角色<select name="role"><option value="MEMBER">成员</option><option value="ADMIN">管理员</option></select></label>${formButtons('添加成员')}</form>`);
  $('#member-form').addEventListener('submit', async event => { event.preventDefault(); const data = new FormData(event.currentTarget); try { await api('POST', `/teams/${state.teamId}/members`, { email: data.get('email').trim(), role: data.get('role') }); closeModal(); toast('成员已加入团队'); await renderView(); } catch (error) { handleError(error); } });
}
async function ticketDetail(id) {
  try {
    const ticket = await api('GET', `/projects/${state.projectId}/tickets/${id}`);
    const [events, members] = await Promise.all([api('GET', `/projects/${state.projectId}/tickets/${id}/events`), api('GET', `/teams/${state.teamId}/members`)]);
    openModal(ticket.title, `<div class="detail-meta">${badge(ticket.status)}<span class="badge open">${escapeHtml(priorityLabels[ticket.priority])}优先级</span><span class="badge open">#${Number(ticket.id)}</span></div><div class="detail-description">${escapeHtml(ticket.description || '暂无描述')}</div><div class="form-grid"><div class="form-two"><label>负责人<select id="detail-assignee"><option value="">未指派</option>${members.map(member => `<option value="${Number(member.userId)}" ${ticket.assigneeId === member.userId ? 'selected' : ''}>${escapeHtml(member.displayName)}</option>`).join('')}</select></label><label>状态<select id="detail-status"><option value="${escapeHtml(ticket.status)}">${escapeHtml(statusLabels[ticket.status])}</option>${transitions[ticket.status].map(status => `<option value="${status}">${statusLabels[status]}</option>`).join('')}</select></label></div><div class="detail-actions"><button id="save-assignee" class="button button-outline" type="button">保存指派</button><button id="save-status" class="button button-outline" type="button">更新状态</button><button id="edit-ticket" class="button button-primary" type="button">编辑工单</button><button id="delete-ticket" class="button button-danger" type="button">删除工单</button></div></div><div class="detail-section"><h4>截止时间</h4><div class="footer-note">${escapeHtml(dateText(ticket.dueAt))}</div></div><div class="detail-section"><h4>操作记录</h4>${events.map(item => `<div class="event-item"><strong>${escapeHtml(item.actorName)}</strong> · ${escapeHtml(item.type)} · ${escapeHtml(dateText(item.createdAt))}</div>`).join('')}</div>`);
    $('#edit-ticket').onclick = () => ticketForm(ticket);
    $('#delete-ticket').onclick = async () => {
      if (!window.confirm(`确定删除工单“${ticket.title}”吗？相关通知和操作记录也会永久删除。`)) return;
      try { await api('DELETE', `/projects/${state.projectId}/tickets/${id}`); state.page = 0; closeModal(); await renderView(); await loadNotificationsCount(); toast('工单已删除'); } catch (error) { handleError(error); }
    };
    $('#save-assignee').onclick = async () => { const value = $('#detail-assignee').value; try { await api('PATCH', `/projects/${state.projectId}/tickets/${id}/assignee`, { assigneeId: value ? Number(value) : null }); toast('指派已更新'); await ticketDetail(id); await renderView(); } catch (error) { handleError(error); } };
    $('#save-status').onclick = async () => { try { await api('PATCH', `/projects/${state.projectId}/tickets/${id}/status`, { status: $('#detail-status').value }); toast('状态已更新'); await ticketDetail(id); await renderView(); await loadNotificationsCount(); } catch (error) { handleError(error); } };
  } catch (error) { handleError(error); }
}

$('#login-tab').onclick = () => setAuthMode('login'); $('#register-tab').onclick = () => setAuthMode('register'); $('#auth-form').onsubmit = authenticate;
$('#logout').onclick = () => logout(); $('#menu-button').onclick = () => $('.sidebar').classList.toggle('open');
document.querySelectorAll('.nav-item').forEach(item => item.onclick = () => setView(item.dataset.view));
$('#team-select').onchange = async event => { state.teamId = Number(event.target.value); state.projectId = null; try { await loadProjects(); await renderView(); } catch (error) { handleError(error); } };
$('#project-select').onchange = event => { state.projectId = Number(event.target.value) || null; state.page = 0; updateProjectActions(); renderView().catch(handleError); };
$('#primary-action').onclick = () => state.view === 'members' ? memberForm() : ticketForm(); $('#new-project').onclick = () => projectForm();
$('#edit-project').onclick = () => { const project = state.projects.find(item => item.id === state.projectId); if (project) projectForm(project); };
$('#delete-project').onclick = deleteProject;
$('#refresh').onclick = async () => { try { await loadTeams(); await loadNotificationsCount(); await renderView(); toast('已刷新'); } catch (error) { handleError(error); } };
$('#modal-close').onclick = closeModal; $('#modal-backdrop').onclick = event => { if (event.target.id === 'modal-backdrop') closeModal(); };
document.addEventListener('keydown', event => { if (event.key === 'Escape') closeModal(); });
$('#page-content').onclick = async event => {
  const row = event.target.closest('[data-ticket]'); if (row) { ticketDetail(Number(row.dataset.ticket)); return; }
  const read = event.target.closest('[data-read]'); if (read) { try { await api('PATCH', `/notifications/${Number(read.dataset.read)}/read`); await renderNotifications(); } catch (error) { handleError(error); } return; }
  if (event.target.id === 'see-all') setView('tickets');
  if (event.target.id === 'prev-page' && state.page > 0) { state.page--; renderView().catch(handleError); }
  if (event.target.id === 'next-page') { state.page++; renderView().catch(handleError); }
};
$('#page-content').onchange = event => { if (event.target.id === 'status-filter') { state.status = event.target.value; state.page = 0; renderView().catch(handleError); } };
$('#modal-body').onclick = event => { if (event.target.id === 'cancel-modal') closeModal(); };
setAuthMode('login'); if (state.token) enterWorkspace();
