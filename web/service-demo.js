(() => {
  const API = '/api/v1';
  const TOKEN_KEY = 'ticketing.local.accessToken';
  const DEMO = {
    customer: ['customer@local.test', 'CustomerLocal2026!'],
    support: ['support@local.test', 'SupportLocal2026!'],
    worker: ['worker@local.test', 'WorkerLocal2026!'],
    admin: ['admin@local.test', 'AdminLocal2026!']
  };
  const roleNames = {CUSTOMER:'客户', SUPPORT:'客服坐席', WORKER:'工作人员', ADMIN:'系统管理员'};
  const navs = {
    CUSTOMER: [['overview','⌂','服务概览'],['tickets','▤','我的工单'],['create','＋','提交工单'],['chat','◌','在线客服'],['contact','☎','联系客服']],
    SUPPORT: [['overview','⌂','服务概览'],['queue','▤','工单队列'],['dispatch','⇢','派单与转派'],['customer','◎','客户历史'],['chat','◌','工单会话']],
    WORKER: [['overview','⌂','工作概览'],['my-tickets','▤','我的工单'],['work-history','↺','派遣记录']],
    ADMIN: [['overview','⌂','运营概览'],['staff','♙','员工与技能'],['templates','▤','快捷回复模板'],['channels','◉','通知记录'],['service-data','▥','服务数据']]
  };
  const statusLabels = {NEW:'待受理',ACCEPTED:'已受理',WAITING_ASSIGNMENT:'待派遣',ASSIGNED:'已派遣',IN_PROGRESS:'处理中',WAITING_CUSTOMER:'等待客户补充',WAITING_ACCEPTANCE:'待客户确认',WAITING_RATING:'待评价',CLOSED:'已完成',CANCELLED:'已取消'};
  const eventLabels = {CREATED:'工单已提交',ACCEPTED:'客服已受理',ASSIGNED:'工单已派遣',WORK_STARTED:'工作人员开始处理',RESOLUTION_SUBMITTED:'处理结果已提交',DELIVERY_CONFIRMED:'客户确认交付',RATED:'客户已评价',CANCELLED:'工单已取消',TRANSFER_REQUESTED:'工作人员申请转派',TRANSFER_APPROVED:'客服批准转派',TRANSFER_REJECTED:'客服退回转派申请'};
  const $ = (selector, root = document) => root.querySelector(selector);
  const $$ = (selector, root = document) => [...root.querySelectorAll(selector)];
  const esc = value => String(value ?? '').replace(/[&<>"']/g, c => ({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[c]));
  const state = {token:localStorage.getItem(TOKEN_KEY), me:null, role:null, page:'overview', tickets:[], categories:[], employees:[], workers:[], templates:[], transfers:[], notifications:[], unread:0, metrics:{}, deliveries:[], activeTicket:null, search:'', status:'ALL', customerMatches:[], ws:null, wsRetry:null, pollTimer:null};
  const niceTime = value => value ? new Intl.DateTimeFormat('zh-CN',{month:'2-digit',day:'2-digit',hour:'2-digit',minute:'2-digit',hour12:false}).format(new Date(value)).replace('/','-') : '—';
  const api = async (path, options = {}) => {
    const headers = new Headers(options.headers || {});
    if (state.token) headers.set('Authorization', `Bearer ${state.token}`);
    if (options.body !== undefined) headers.set('Content-Type','application/json');
    const response = await fetch(`${API}${path}`, {...options, headers, body: options.body === undefined ? undefined : JSON.stringify(options.body)});
    if (response.status === 401) { logout(false); throw new Error('登录已过期，请重新登录。'); }
    if (!response.ok) {
      const payload = await response.json().catch(() => ({}));
      throw new Error(payload.detail || payload.message || payload.error || payload.title || `请求失败（${response.status}）`);
    }
    return response.status === 204 ? null : response.json();
  };
  const toast = message => {
    const node = document.createElement('div'); node.className = 'toast'; node.textContent = message;
    $('#toast-stack').append(node); setTimeout(() => node.remove(), 3600);
  };
  const fmtTicket = raw => ({...raw, apiId:raw.id, id:raw.ticketNumber, customer:raw.customerName, phone:raw.customerPhone, created:niceTime(raw.createdAt), support:raw.supportEmployeeNo || '', worker:raw.workerEmployeeNo || '', urgency:raw.urgency || 'NORMAL'});
  const ticket = id => state.tickets.find(item => String(item.apiId) === String(id) || item.id === id);
  const roleData = () => ({
    CUSTOMER:{name:state.me.displayName,code:'客户账号',greeting:`${state.me.displayName}，你好`,descriptor:'在这里提交问题、查看工单进度，也可以和客服继续沟通。'},
    SUPPORT:{name:state.me.displayName,code:`客服工号 ${state.me.employeeNo || ''}`,greeting:`${state.me.displayName}，你好`,descriptor:'处理客户工单、关联历史记录，并人工确认工作人员派遣。'},
    WORKER:{name:state.me.displayName,code:`工作人员 ${state.me.employeeNo || ''}`,greeting:`${state.me.displayName}，你好`,descriptor:'查看派给你的工单、处理要求和完整流转路径。'},
    ADMIN:{name:state.me.displayName,code:`管理员 ${state.me.employeeNo || ''}`,greeting:'运营管理工作台',descriptor:'管理员工账号与技能，查看真实工单和通知发送记录。'}
  }[state.role]);
  const stat = (label,value,caption,icon) => `<div class="metric-card"><div class="metric-top"><span>${esc(label)}</span><span class="metric-icon">${icon}</span></div><div class="metric-value">${esc(value)}</div><div class="metric-caption">${esc(caption)}</div></div>`;
  const pill = status => `<span class="status-pill status-${String(status).toLowerCase()}">${esc(statusLabels[status] || status)}</span>`;
  const heading = (title,subtitle,actions='') => `<div class="page-heading"><div><div class="eyebrow">${esc(roleNames[state.role])}工作台</div><h1>${esc(title)}</h1><p>${esc(subtitle)}</p></div><div class="heading-actions">${actions}</div></div>`;
  const activity = rows => `<div class="activity-list">${rows.map(([icon,title,body,time])=>`<div class="activity-row"><div class="activity-bullet">${icon}</div><div><b>${esc(title)}</b><p>${esc(body)}</p></div><time>${esc(time)}</time></div>`).join('')}</div>`;
  const timeline = items => `<div class="timeline">${items.map(item=>`<div class="timeline-item"><span class="timeline-mark"></span><div class="event-detail"><b>${esc(item.title)}</b><p>${esc(item.body || '')}</p><time>${esc(niceTime(item.createdAt))}${item.actorName ? ` · ${esc(item.actorName)}` : ''}</time></div></div>`).join('') || '<div class="empty-state">暂无流转记录</div>'}</div>`;
  const table = items => `<div class="table-panel"><table class="table"><thead><tr><th>工单编号</th><th>主题与分类</th><th>${state.role === 'CUSTOMER' ? '提交人' : '客户'}</th><th>当前状态</th><th>处理人员</th><th>操作</th></tr></thead><tbody>${items.length ? items.map(item=>`<tr><td><b>${esc(item.id)}</b><small>${esc(item.created)}</small></td><td><b>${esc(item.title)}</b><small>${esc(item.category)} · ${item.difficulty==='HARD'?'困难':item.difficulty==='MEDIUM'?'中等':'简单'} · ${item.urgency==='URGENT'?'紧急':item.urgency==='HIGH'?'较急':'普通'}</small></td><td>${esc(item.customer || '—')}</td><td>${pill(item.status)}</td><td>${esc(item.worker || '—')}</td><td><div class="table-actions"><button class="button small" data-action="detail" data-id="${item.apiId}">详情</button>${state.role==='SUPPORT'&&item.status==='NEW'?`<button class="button small soft" data-action="accept" data-id="${item.apiId}">受理</button>`:''}${state.role==='SUPPORT'&&['ACCEPTED','WAITING_ASSIGNMENT'].includes(item.status)?`<button class="button small soft" data-action="dispatch" data-id="${item.apiId}">派单</button>`:''}</div></td></tr>`).join('') : '<tr><td class="empty-state" colspan="6">没有符合条件的工单</td></tr>'}</tbody></table></div>`;
  const activeTickets = () => state.tickets.filter(t=>!['CLOSED','CANCELLED'].includes(t.status));
  const supportQueue = () => state.tickets.filter(t=>['NEW','ACCEPTED','WAITING_ASSIGNMENT'].includes(t.status));
  const workerTickets = () => state.tickets.filter(t=>!['CLOSED','CANCELLED'].includes(t.status));
  const filteredTickets = (rows=state.tickets) => rows.filter(t=>(state.status==='ALL'||t.status===state.status)&&(!state.search||`${t.id} ${t.title} ${t.category} ${t.customer}`.toLowerCase().includes(state.search.toLowerCase())));

  async function login(email,password) {
    const response = await fetch(`${API}/auth/login`,{method:'POST',headers:{'Content-Type':'application/json'},body:JSON.stringify({email,password})});
    const result = await response.json().catch(()=>({}));
    if (!response.ok) throw new Error('邮箱或密码不正确。');
    state.token=result.accessToken; localStorage.setItem(TOKEN_KEY,state.token);
    state.me=await api('/service/me'); state.role=state.me.role;
    if (!navs[state.role]) throw new Error('此账号没有工单系统角色。');
    $('#auth-screen').hidden=true; $('#app-shell').hidden=false; state.page='overview'; state.activeTicket=null;
    await loadData(); render(); connectNotifications();
  }
  function logout(showMessage=true) {
    if (state.ws) { state.ws.close(); state.ws=null; }
    clearTimeout(state.wsRetry); clearInterval(state.pollTimer); state.pollTimer=null; localStorage.removeItem(TOKEN_KEY); state.token=null; state.me=null; state.role=null;
    $('#auth-screen').hidden=false; $('#app-shell').hidden=true;
    if (showMessage) toast('已退出登录。');
  }
  async function loadData() {
    const ticketResponse = await api('/service/tickets?page=0&size=100');
    state.tickets=ticketResponse.items.map(fmtTicket);
    const calls=[api('/service/categories'),api('/service/notifications')];
    if (state.role==='SUPPORT') calls.push(api('/service/transfer-requests?status=REQUESTED'),api('/service/workers'),api('/service/reply-templates'));
    if (state.role==='ADMIN') calls.push(api('/service/admin/employees'),api('/service/admin/metrics'),api('/service/admin/external-deliveries'),api('/service/admin/reply-templates'));
    const results=await Promise.all(calls); state.categories=results[0];
    const notice=results[1]; state.notifications=notice.items; state.unread=notice.unread;
    let i=2;
    if (state.role==='SUPPORT') { state.transfers=results[i++]; state.workers=results[i++]; state.templates=results[i++]; }
    if (state.role==='ADMIN') { state.employees=results[i++]; state.metrics=results[i++]; state.deliveries=results[i++]; state.templates=results[i++]; }
    if (state.role==='WORKER') state.workers=[];
    if (state.role==='CUSTOMER') state.transfers=[];
  }
  async function refresh() { if (!state.token) return; await loadData(); render(); }
  function renderShell() {
    const current=roleData(); $('#avatar').textContent=current.name.slice(0,1); $('#user-name').textContent=current.name;
    $('#user-code').textContent=current.code; $('#notification-dot').hidden=state.unread===0;
    const items=navs[state.role]; $('#navigation').innerHTML=items.map(([key,icon,label])=>`<a href="#${key}" class="nav-item ${state.page===key?'active':''}" data-page="${key}"><span class="nav-icon">${icon}</span><span class="nav-label">${label}</span>${key==='queue'&&supportQueue().length?`<span class="nav-count">${supportQueue().length}</span>`:''}</a>`).join('');
    $('#page-title').textContent=(items.find(row=>row[0]===state.page)||[])[2]||'服务概览';
  }
  function render() {
    if (!state.me) return;
    renderShell();
    const views={overview:renderOverview,tickets:renderTickets,create:renderCreate,chat:renderChat,contact:renderContact,queue:renderQueue,dispatch:renderDispatch,customer:renderCustomerHistory,'my-tickets':renderMyTickets,'work-history':renderWorkHistory,staff:renderStaff,templates:renderTemplates,channels:renderChannels,'service-data':renderServiceData};
    $('#page-content').innerHTML=(views[state.page]||renderOverview)();
    if(state.page==='chat') scrollChat();
  }
  function renderOverview() {
    const recent=state.tickets.slice(0,5), active=activeTickets(), myName=state.me.displayName;
    if(state.role==='CUSTOMER') return `${heading(roleData().greeting,roleData().descriptor,`<button class="button" data-page="contact">◌ 在线联系客服</button><button class="button primary" data-page="create">＋ 提交工单</button>`)}
      <div class="metric-grid">${stat('处理中工单',active.filter(t=>['ASSIGNED','IN_PROGRESS'].includes(t.status)).length,'仍在跟进','◷')}${stat('待评价工单',state.tickets.filter(t=>t.status==='WAITING_RATING').length,'处理完成后请评价','☆')}${stat('全部工单',state.tickets.length,'个人服务记录','▤')}${stat('未读通知',state.unread,'状态更新会即时推送','◉')}</div>
      <div class="two-col"><section class="panel"><div class="panel-header"><div><h3>最近工单</h3><p>工单详情包含处理记录</p></div><button class="text-link" data-page="tickets">查看全部 →</button></div>${table(recent)}</section><section class="panel"><div class="panel-header"><div><h3>本地数据说明</h3><p>此账号的数据写入本机 MySQL</p></div></div><div class="helper-card">你可以提交工单、和客服发消息、查看处理进度，并在交付后提交评价。邮件和短信只记录发送意图，不会真的发出。</div></section></div>`;
    if(state.role==='SUPPORT') return `${heading(roleData().greeting,roleData().descriptor,`<button class="button" data-page="customer">◎ 客户历史</button><button class="button primary" data-page="queue">查看工单队列 →</button>`)}
      <div class="metric-grid">${stat('待受理',supportQueue().filter(t=>t.status==='NEW').length,'客服首次响应','◷')}${stat('待派遣',supportQueue().filter(t=>['ACCEPTED','WAITING_ASSIGNMENT'].includes(t.status)).length,'需要人工确认人员','⇢')}${stat('待审转派',state.transfers.length,'工作人员申请','↺')}${stat('未读通知',state.unread,'消息实时推送','◉')}</div>
      <div class="two-col"><section class="panel"><div class="panel-header"><div><h3>待处理工单</h3><p>按创建时间排序</p></div><button class="text-link" data-page="queue">打开队列 →</button></div>${table(supportQueue().slice(0,5))}</section><section class="panel"><div class="panel-header"><div><h3>派单规则</h3><p>由客服确认后写入派遣历史</p></div></div><div class="helper-card">系统根据技能标签、技术等级、当前工单量和处理效率给出推荐排序。客服可查看全部工作人员并手动派单，覆盖不匹配人员时需要记录原因。</div></section></div>`;
    if(state.role==='WORKER') return `${heading(roleData().greeting,roleData().descriptor,`<button class="button" data-page="work-history">↺ 查看派遣路径</button>`)}
      <div class="metric-grid">${stat('分配给我的工单',state.tickets.length,'包含已完成记录','▤')}${stat('待开始',state.tickets.filter(t=>t.status==='ASSIGNED').length,'已派给你','◷')}${stat('处理中',state.tickets.filter(t=>t.status==='IN_PROGRESS').length,'处理后请提交结果','⚙')}${stat('未读通知',state.unread,'新派单会即时提醒','◉')}</div>
      <div class="two-col"><section class="panel"><div class="panel-header"><div><h3>我的工单</h3><p>打开详情查看要求和派遣路径</p></div><button class="text-link" data-page="my-tickets">查看全部 →</button></div>${table(recent)}</section><section class="panel"><div class="panel-header"><div><h3>处理流程</h3><p>完整记录每一次流转</p></div></div><div class="helper-card">开始处理后可提交过程和结果。遇到无法处理的情况，可向客服申请转派，并填写原因。</div></section></div>`;
    const m=state.metrics;
    return `${heading(roleData().greeting,roleData().descriptor,`<button class="button" data-page="channels">◉ 查看通知记录</button><button class="button primary" data-page="staff">管理员工 →</button>`)}
      <div class="metric-grid">${stat('工单总量',m.totalTickets??0,'数据库中的工单数','▤')}${stat('待受理',m.newTickets??0,'需要客服处理','◷')}${stat('进行中',m.inProgressTickets??0,'处理中工单','⚙')}${stat('办结率',`${m.closureRatePercent??0}%`,`已完成 ${m.closedTickets??0} 张`,'✓')}</div>
      <div class="two-col"><section class="panel"><div class="panel-header"><div><h3>近期工单</h3><p>实际数据库记录</p></div><button class="text-link" data-page="service-data">查看服务数据 →</button></div>${table(recent)}</section><section class="panel"><div class="panel-header"><div><h3>评价概况</h3><p>${m.ratingCount??0} 条评价</p></div></div><div class="stat-line"><div class="stat-box"><small>服务态度</small><b>${m.averageAttitude??0} / 5</b></div><div class="stat-box"><small>处理速度</small><b>${m.averageSpeed??0} / 5</b></div><div class="stat-box"><small>解决效果</small><b>${m.averageResult??0} / 5</b></div><div class="stat-box"><small>平均处理时长</small><b>${m.averageWorkMinutes??0} 分钟</b></div></div></section></div>`;
  }
  function renderTickets() {
    const items=filteredTickets();
    return `${heading(state.role==='CUSTOMER'?'我的工单':'全部工单','支持按工单号、主题关键词和状态查找。',state.role==='CUSTOMER'?`<button class="button primary" data-page="create">＋ 提交工单</button>`:'')}
      <div class="data-toolbar"><div class="filters"><input class="search-input" id="ticket-search" placeholder="搜索编号、主题或客户…" value="${esc(state.search)}"><select class="filter-select" id="ticket-filter"><option value="ALL">所有状态</option>${Object.entries(statusLabels).map(([key,label])=>`<option value="${key}" ${state.status===key?'selected':''}>${label}</option>`).join('')}</select></div><span class="helper">当前载入 ${items.length} 张工单</span></div>${table(items)}`;
  }
  function renderCreate() {
    return `${heading('提交服务工单','提交后系统生成编号，并通知客服坐席。',`<button class="button" data-page="tickets">查看我的工单</button>`)}<div class="content-split"><section class="panel"><div class="panel-header"><div><h3>工单信息</h3><p>请填写准确的类别和问题描述</p></div></div>
      <form id="create-form" class="ticket-form"><div class="form-field"><label for="new-title">问题标题</label><input id="new-title" required maxlength="200" placeholder="简要概括问题"></div><div class="form-field"><label for="new-category">工单类别</label><select id="new-category" required>${state.categories.map(c=>`<option value="${c.id}">${esc(c.name)}</option>`).join('')}</select></div>
      <div class="form-field"><label for="new-difficulty">预估难度</label><select id="new-difficulty"><option value="EASY">简单</option><option value="MEDIUM">中等</option><option value="HARD">困难</option></select></div><div class="form-field"><label for="new-urgency">紧急程度</label><select id="new-urgency"><option value="NORMAL">普通</option><option value="HIGH">较急</option><option value="URGENT">紧急</option></select></div>
      <div class="form-field full"><label for="new-description">问题描述</label><textarea id="new-description" required maxlength="10000" placeholder="问题发生时间、影响范围以及已尝试的处理方式"></textarea><span class="helper">本地版本暂未接入附件存储。</span></div><div class="form-field full"><button class="button primary" type="submit">提交工单 →</button></div></form></section>
      <aside class="contact-card"><div class="panel-header"><div><h3>提交后的流程</h3><p>每个节点会写入工单流转记录</p></div></div>${activity([['＋','自动生成工单编号','编号由后端生成并保证唯一。','1'],['◎','客服受理','客服登录后关联客户信息和历史工单。','2'],['⇢','人工确认派单','系统推荐人员，客服确认下发。','3'],['✓','交付与评价','客户确认后提交服务评价。','4']])}</aside></div>`;
  }
  function chatRows() {
    const rows=state.tickets.filter(t=>state.role==='CUSTOMER'||state.role==='SUPPORT'||!['CLOSED','CANCELLED'].includes(t.status));
    return rows.map(t=>`<div class="chat-contact ${String(t.apiId)===String(state.activeTicket)?'active':''}" data-action="select-chat" data-id="${t.apiId}"><div class="avatar">${esc(t.category.slice(0,1))}</div><div><b>${esc(t.category)} · ${esc(t.id.slice(-6))}</b><small>${esc(t.title)}</small></div><time>${esc(t.created)}</time></div>`).join('') || '<div class="empty-state">还没有可沟通的工单</div>';
  }
  function renderChat() {
    if(!state.activeTicket && state.tickets.length) state.activeTicket=state.tickets[0].apiId;
    const current=ticket(state.activeTicket);
    if(!current) return `${heading('在线沟通','消息与工单关联，保存到本机 MySQL。')}<div class="panel empty-state">当前没有工单会话。请先提交工单或等待客服受理。</div>`;
    const sender=state.role==='CUSTOMER'?'CUSTOMER':state.role==='WORKER'?'WORKER':'SUPPORT';
    const messages=current.messages||[];
    return `${heading('在线沟通','围绕具体工单发送消息，另一方会收到站内即时通知。',`<button class="button" data-action="detail" data-id="${current.apiId}">工单详情</button>`)}
      <div class="chat-layout"><aside class="chat-list"><h3>工单会话</h3>${chatRows()}</aside><section class="chat-window"><div class="chat-head"><div><b>${esc(current.title)}</b><small>${esc(current.id)} · 客服工号 ${esc(current.support||'待分配')}</small></div><button class="button small" data-action="detail" data-id="${current.apiId}">查看进度</button></div>
      <div class="chat-stream" id="chat-stream"><div class="chat-date">${esc(current.id)}</div>${messages.map(m=>{const mine=m.senderRole===state.role;const employeeNo=roleNames[m.senderRole]||m.senderRole;return `<div class="chat-bubble ${mine?'mine':''}"><div class="avatar">${esc(m.senderName.slice(0,1))}</div><div class="bubble-text">${esc(m.content)}<time>${esc(m.senderName)} · ${esc(niceTime(m.createdAt))}${m.senderRole==='SUPPORT'&&current.support?` · ${esc(current.support)}`:''}</time></div></div>`;}).join('')}</div>
      <form class="chat-compose" id="chat-form">${state.role==='SUPPORT'?`<select id="reply-template" class="filter-select"><option value="">快捷回复</option>${state.templates.map(t=>`<option value="${t.id}">${esc(t.name)}</option>`).join('')}</select><button class="button small" type="button" data-action="use-template">插入</button>`:''}<input id="chat-input" maxlength="4000" placeholder="输入消息，按 Enter 发送…" autocomplete="off" ${['CLOSED','CANCELLED'].includes(current.status)?'disabled':''}><button class="button primary" type="submit" ${['CLOSED','CANCELLED'].includes(current.status)?'disabled':''}>发送</button></form></section></div>`;
  }
  function renderContact() {
    return `${heading('联系客服','本地版本通过工单会话沟通，真实电话线路和短信服务尚未接入。')}
      <div class="content-split"><section class="panel"><div class="panel-header"><div><h3>选择一个工单继续沟通</h3><p>消息会和工单一起保存</p></div></div>${table(state.tickets.filter(t=>!['CLOSED','CANCELLED'].includes(t.status)))}</section><aside class="contact-card"><div class="contact-method"><div class="contact-icon">◌</div><div><b>在线客服</b><small>通过工单会话发送文字消息</small></div><button class="button primary" data-page="chat">打开会话</button></div><div class="helper-card">本地示例环境没有接入电话网关、邮件或短信供应商，因此不会拨打电话或发送外部消息。</div></aside></div>`;
  }
  function renderQueue() {
    return `${heading('工单队列','客服可以受理新工单、查看客户历史并启动人工派单。')}
      <div class="data-toolbar"><div class="filters"><input class="search-input" id="ticket-search" placeholder="搜索编号、主题或客户…" value="${esc(state.search)}"><select id="ticket-filter" class="filter-select"><option value="ALL">所有状态</option>${Object.entries(statusLabels).map(([key,label])=>`<option value="${key}" ${state.status===key?'selected':''}>${label}</option>`).join('')}</select></div><span class="helper">队列 ${supportQueue().length} 张</span></div>${table(filteredTickets(supportQueue()))}`;
  }
  function renderDispatch() {
    const waiting=state.tickets.filter(t=>['ACCEPTED','WAITING_ASSIGNMENT'].includes(t.status));
    return `${heading('派单与转派','查看智能推荐，由客服人工选择处理人员并确认下发。')}
      <div class="content-split"><section class="panel"><div class="panel-header"><div><h3>等待派遣</h3><p>${waiting.length} 张工单可以派单</p></div></div>${waiting.length?waiting.map(t=>`<div class="transfer-card"><div class="transfer-head"><b>${esc(t.id)} · ${esc(t.title)}</b>${pill(t.status)}</div><p>${esc(t.category)} · 难度 ${t.difficulty==='HARD'?'困难':t.difficulty==='MEDIUM'?'中等':'简单'} · ${t.urgency==='URGENT'?'紧急':t.urgency==='HIGH'?'较急':'普通'}</p><div class="transfer-actions"><button class="button primary small" data-action="dispatch" data-id="${t.apiId}">查看推荐并派单</button><button class="button small" data-action="history" data-id="${t.apiId}">客户历史</button></div></div>`).join(''):'<div class="empty-state">当前没有待派遣工单</div>'}</section><aside class="panel"><div class="panel-header"><div><h3>转派申请</h3><p>工作人员请求客服重新分配</p></div><span class="status-pill status-waiting_assignment">${state.transfers.length} 待审核</span></div>${renderTransfers()}</aside></div>`;
  }
  function renderTransfers() {
    if(!state.transfers.length) return '<div class="empty-state">暂无待审核转派申请</div>';
    return state.transfers.map(t=>`<article class="transfer-card"><div class="transfer-head"><b>${esc(t.ticketNumber)} · ${esc(t.ticketTitle)}</b>${pill(t.status)}</div><div class="transfer-meta">申请人 ${esc(t.requesterName)}（${esc(t.requesterEmployeeNo)}） · ${esc(niceTime(t.createdAt))}</div><p>${esc(t.reason)}</p><div class="transfer-actions"><button class="button primary small" data-action="approve-transfer" data-id="${t.id}">批准并重新派单</button><button class="button small danger" data-action="reject-transfer" data-id="${t.id}">退回申请</button></div></article>`).join('');
  }
  function renderCustomerHistory() {
    return `${heading('客户历史记录','客服使用客户邮箱或完整手机号查询，查看以往工单和处理结果。')}<div class="panel"><div class="data-toolbar"><div class="filters"><input class="search-input" id="customer-search" placeholder="客户邮箱或完整手机号"><button class="button primary" data-action="customer-search">查询客户</button></div><span class="helper">账号匹配优先；手机号查询会标记为未验证</span></div><div id="customer-result">${state.customerMatches.length?renderCustomerMatches():'<div class="empty-state">输入邮箱或手机号查询客户。</div>'}</div></div>`;
  }
  function renderCustomerMatches() {
    return state.customerMatches.map(c=>`<article class="customer-history"><b>${esc(c.displayName)} · ${esc(c.email)}</b><small>${esc(c.phone||'未登记手机号')} · ${c.matchType==='EXACT_ACCOUNT'?'账号匹配':'手机号匹配，未验证'}</small><div class="transfer-actions"><button class="button small soft" data-action="load-customer-history" data-id="${c.id}" data-name="${esc(c.displayName)}">查看历史工单</button></div></article>`).join('');
  }
  function renderMyTickets() { return `${heading('分配给我的工单','仅显示分配给当前工作人员的工单，详情中可查看每次派遣。')}${table(filteredTickets())}`; }
  function renderWorkHistory() {
    return `${heading('派遣记录','从任意工单详情中查看派遣时间、客服、工作人员和转派过程。')}${table(filteredTickets())}<div class="helper-card" style="margin-top:14px">打开工单详情即可查看完整流转时间线与每次指派记录。</div>`;
  }
  function renderStaff() {
    return `${heading('员工与技能','员工账号由管理员创建，工号自动生成；技能和在岗状态会影响派单建议。',`<button class="button primary" data-action="add-employee">＋ 创建员工</button>`)}
      <div class="table-panel"><table class="table"><thead><tr><th>工号</th><th>员工</th><th>角色</th><th>技能</th><th>值班状态</th><th>管理</th></tr></thead><tbody>${state.employees.map((e,index)=>`<tr><td><b>${esc(e.employeeNo)}</b></td><td><b>${esc(e.displayName)}</b><small>${esc(e.email)}</small></td><td>${e.type==='SUPPORT'?'客服坐席':e.type==='WORKER'?'工作人员':'管理员'}</td><td><div class="worker-skill">${(e.skills||[]).map(s=>`<span class="skill-chip">${esc(s.category)} · ${s.level}级</span>`).join('')||'<span class="table-subtitle">未配置技能</span>'}</div></td><td>${e.workStatus==='ON_DUTY'?'<span class="status-pill status-closed">值班中</span>':'<span class="status-pill status-cancelled">休息中</span>'}</td><td><div class="table-actions">${e.type==='WORKER'?`<button class="button small" data-action="edit-skills" data-index="${index}">配置技能</button>`:''}<button class="button small soft" data-action="toggle-status" data-id="${e.id}" data-status="${e.workStatus}">${e.workStatus==='ON_DUTY'?'设为休息':'设为值班'}</button></div></td></tr>`).join('')}</tbody></table></div>`;
  }
  function renderTemplates() {
    return `${heading('快捷回复模板','客服可在会话中插入标准回复；管理员可创建、修改或停用模板。',state.role==='ADMIN'?`<button class="button primary" data-action="add-template">＋ 新建模板</button>`:'')}
      <div class="table-panel"><table class="table"><thead><tr><th>模板名称</th><th>适用类别</th><th>回复内容</th><th>状态</th>${state.role==='ADMIN'?'<th>操作</th>':''}</tr></thead><tbody>${state.templates.map(t=>`<tr><td><b>${esc(t.name)}</b></td><td>${esc(t.category||'通用')}</td><td>${esc(t.content)}</td><td>${t.active===false?'已停用':'使用中'}</td>${state.role==='ADMIN'?`<td><div class="table-actions"><button class="button small" data-action="edit-template" data-id="${t.id}">编辑</button><button class="button small danger" data-action="remove-template" data-id="${t.id}">停用</button></div></td>`:''}</tr>`).join('')||'<tr><td colspan="5" class="empty-state">暂无快捷回复模板</td></tr>'}</tbody></table></div>`;
  }
  function renderChannels() {
    return `${heading('通知与外部通道','站内通知通过 WebSocket 推送。短信和邮件当前只写入待发送记录，不会连接外部供应商。')}
      <section class="panel"><div class="panel-header"><div><h3>当前本地通道</h3><p>第三方发送服务需要供应商账号与配置</p></div></div><div class="channel-row"><div class="channel-icon">◉</div><div><b>站内即时通知</b><small>JWT 鉴权的 WebSocket 推送工单状态和新消息。</small></div><span class="status-pill status-closed">本地可用</span></div><div class="channel-row"><div class="channel-icon">✉</div><div><b>邮件通知</b><small>保存通知记录，尚未配置 SMTP。</small></div><span class="config-state">未配置</span></div><div class="channel-row"><div class="channel-icon">▣</div><div><b>短信通知</b><small>保存通知记录，尚未配置短信服务商。</small></div><span class="config-state">未配置</span></div></section>
      <h2 class="section-title">最近外部发送记录</h2><div class="table-panel"><table class="table"><thead><tr><th>时间</th><th>渠道</th><th>状态</th><th>内容</th></tr></thead><tbody>${state.deliveries.map(d=>`<tr><td>${esc(niceTime(d.createdAt))}</td><td>${d.channel==='EMAIL'?'邮件':'短信'}</td><td>${esc(d.status)}</td><td>${esc(d.message)}</td></tr>`).join('')||'<tr><td colspan="4" class="empty-state">尚无外部发送记录</td></tr>'}</tbody></table></div>`;
  }
  function renderServiceData() {
    const cats=state.categories.map(c=>`<span class="skill-chip">${esc(c.name)} · ${esc(c.code)}</span>`).join('');
    return `${heading('服务数据','统计数据由当前本机 MySQL 中的工单和评价实时计算。',`<button class="button" data-action="add-category">＋ 新建分类</button>`)}<div class="metric-grid">${stat('工单总量',state.metrics.totalTickets??0,'当前数据总数','▤')}${stat('等待分派',state.metrics.waitingAssignmentTickets??0,'已受理及待派遣','⇢')}${stat('已完成',state.metrics.closedTickets??0,`办结率 ${state.metrics.closureRatePercent??0}%`,'✓')}${stat('评价数量',state.metrics.ratingCount??0,'平均解决效果 '+(state.metrics.averageResult??0),'☆')}</div><section class="panel"><div class="panel-header"><div><h3>工单分类</h3><p>当前有效分类</p></div></div><div class="worker-skill">${cats||'暂无分类'}</div></section><h2 class="section-title">工单记录</h2>${table(state.tickets)}`;
  }

  function modal(title,subtitle,body,actions='') {
    $('#modal').innerHTML=`<div class="modal-head"><div><h2>${esc(title)}</h2><p>${esc(subtitle||'')}</p></div><button class="modal-close" data-action="close-modal" aria-label="关闭">×</button></div><div class="modal-body">${body}</div>${actions?`<div class="modal-actions">${actions}</div>`:''}`;
    $('#modal-backdrop').hidden=false;
  }
  function closeModal(){ $('#modal-backdrop').hidden=true; }
  async function openDetail(id) {
    const item=ticket(id); if(!item)return;
    try {
      const [detail,events,assignments]=await Promise.all([api(`/service/tickets/${item.apiId}`),api(`/service/tickets/${item.apiId}/events`),api(`/service/tickets/${item.apiId}/assignments`)]);
      const actions=[];
      if(state.role==='SUPPORT'&&detail.status==='NEW')actions.push(`<button class="button primary" data-action="accept" data-id="${item.apiId}">受理工单</button>`);
      if(state.role==='SUPPORT'&&['ACCEPTED','WAITING_ASSIGNMENT'].includes(detail.status))actions.push(`<button class="button primary" data-action="dispatch" data-id="${item.apiId}">人工派单</button>`);
      if(state.role==='WORKER'&&detail.status==='ASSIGNED')actions.push(`<button class="button primary" data-action="start-work" data-id="${item.apiId}">开始处理</button>`);
      if(state.role==='WORKER'&&detail.status==='IN_PROGRESS')actions.push(`<button class="button" data-action="request-transfer" data-id="${item.apiId}">申请转派</button><button class="button primary" data-action="resolve" data-id="${item.apiId}">提交处理结果</button>`);
      if(state.role==='CUSTOMER'&&detail.status==='WAITING_ACCEPTANCE')actions.push(`<button class="button primary" data-action="confirm-delivery" data-id="${item.apiId}">确认交付</button>`);
      if(state.role==='CUSTOMER'&&detail.status==='WAITING_RATING')actions.push(`<button class="button primary" data-action="rate" data-id="${item.apiId}">评价服务</button>`);
      if(state.role==='CUSTOMER'&&['NEW','ACCEPTED'].includes(detail.status))actions.push(`<button class="button danger" data-action="cancel" data-id="${item.apiId}">取消工单</button>`);
      actions.push(`<button class="button" data-action="select-chat" data-id="${item.apiId}">打开会话</button>`);
      const mappedEvents=events.map(e=>({title:eventLabels[e.type]||e.type,body:e.newValue||e.oldValue||'',actorName:e.actorName,createdAt:e.createdAt}));
      const assignHtml=assignments.length?`<h3 class="section-title">派遣路径</h3>${timeline(assignments.map(a=>({title:`派给 ${a.workerName}（${a.workerEmployeeNo}）`,body:`客服 ${a.supportEmployeeNo} · ${a.reason||'客服确认派遣'} · 推荐评分 ${a.score} · 工作量 ${a.workloadUnits}`,createdAt:a.assignedAt,actorName:a.assignedBy})))}`:'';
      modal(detail.ticketNumber,`${detail.category} · ${detail.title}`,`<div class="stat-line"><div class="stat-box"><small>状态</small><b>${esc(statusLabels[detail.status]||detail.status)}</b></div><div class="stat-box"><small>客户 / 联系电话</small><b>${esc(detail.customerName)} · ${esc(detail.customerPhone||'未登记')}</b></div><div class="stat-box"><small>客服工号</small><b>${esc(detail.supportEmployeeNo||'待受理')}</b></div><div class="stat-box"><small>工作人员</small><b>${esc(detail.workerEmployeeNo||'待派遣')}</b></div></div><div class="customer-history"><b>问题描述</b><p>${esc(detail.description)}</p>${detail.resolution?`<p><strong>处理结果：</strong>${esc(detail.resolution)}</p>`:''}</div><h3 class="section-title">工单流转</h3>${timeline(mappedEvents)}${assignHtml}`,actions.join(''));
    } catch(e){toast(e.message);}
  }
  async function openDispatch(id) {
    const item=ticket(id); if(!item)return;
    try {
      const [recommendations,workers]=await Promise.all([api(`/service/tickets/${item.apiId}/recommendations`),state.workers.length?Promise.resolve(state.workers):api('/service/workers')]);
      state.workers=workers;
      const ordered=[...recommendations,...workers.filter(w=>!recommendations.some(r=>r.employeeId===w.id))];
      const rows=ordered.map((w,index)=>{const recommended=Number.isFinite(w.employeeId);const profileId=recommended?w.employeeId:w.id;const rec=recommended?w:recommendations.find(r=>r.employeeId===w.id);const skills=w.skills||[];const level=rec?.skillLevel??(skills.find(s=>s.categoryId===item.categoryId)?.level||0);const workStatus=rec?.workStatus||w.workStatus;const inactive=workStatus!=='ON_DUTY';const reason=rec?.reason||skills.map(s=>`${s.category} ${s.level}级`).join(' / ')||'未配置技能';return `<label class="recommend-row"><span class="rank">${index+1}</span><span><b>${esc(w.displayName)}（${esc(w.employeeNo)}）</b><small>${inactive?'不在岗':`技能等级 ${level}`} · ${esc(reason)} ${rec?.score!==undefined?`· ${rec.activeTicketCount} 张在手`:''}</small></span><input type="radio" name="dispatch-worker" value="${profileId}" ${index===0?'checked':''}></label>`;}).join('');
      const body=`<div class="customer-history"><b>${esc(item.id)} · ${esc(item.title)}</b><p>${esc(item.category)} · 难度 ${item.difficulty==='HARD'?'困难':item.difficulty==='MEDIUM'?'中等':'简单'} · ${item.urgency==='URGENT'?'紧急':item.urgency==='HIGH'?'较急':'普通'}</p></div><div class="recommend-list">${rows||'<div class="empty-state">还没有工作人员账号，请先在管理员工作台创建。</div>'}</div><div class="form-field" style="margin-top:14px"><label for="override-reason">人工覆盖推荐的原因（不覆盖可留空）</label><textarea id="override-reason" placeholder="人员不在岗或技能等级不足时，至少填写 10 个字"></textarea></div>`;
      modal('确认工单派遣','系统排序提供建议，最终由客服人工确认',body,`<button class="button" data-action="close-modal">取消</button><button class="button primary" data-action="confirm-dispatch" data-id="${item.apiId}" ${ordered.length?'':'disabled'}>确认派单</button>`);
    } catch(e){toast(e.message);}
  }
  async function openHistory(id) {
    const item=ticket(id); if(!item)return;
    try {
      const context=await api(`/service/tickets/${item.apiId}/customer-context`);
      modal('客户历史关联',`${context.customer.displayName} · ${context.customer.email}`,`<div class="customer-history"><b>${esc(context.customer.displayName)} · ${esc(context.customer.phone||'未登记手机号')}</b><small>${esc(context.customer.matchType==='EXACT_ACCOUNT'?'账号精确匹配':'未验证联系方式')}</small></div>${table(context.history.map(fmtTicket))||'<div class="empty-state">没有历史工单</div>'}`,`<button class="button" data-action="close-modal">关闭</button>`);
    } catch(e){toast(e.message);}
  }
  async function openTransferReview(id,approve) {
    const transfer=state.transfers.find(t=>String(t.id)===String(id)); if(!transfer)return;
    const item=ticket(transfer.ticketId);
    if(!approve) {modal('退回转派申请',`${transfer.ticketNumber} · 请说明原因`,`<div class="customer-history"><b>${esc(transfer.requesterName)} 的申请</b><p>${esc(transfer.reason)}</p></div><div class="form-field"><label for="review-note">退回说明（至少 3 个字）</label><textarea id="review-note"></textarea></div>`,`<button class="button" data-action="close-modal">取消</button><button class="button danger" data-action="confirm-reject-transfer" data-id="${id}">确认退回</button>`);return; }
    try {
      const workers=state.workers.length?state.workers:await api('/service/workers'); state.workers=workers;
      const choices=workers.filter(w=>w.id!==item?.workerId);
      modal('批准并重新派单',`${transfer.ticketNumber} · 请选择新的处理人员`,`<div class="customer-history"><b>${esc(transfer.requesterName)}（${esc(transfer.requesterEmployeeNo)}）</b><p>${esc(transfer.reason)}</p></div><div class="form-field"><label for="transfer-target">重新派给</label><select id="transfer-target">${choices.map(w=>`<option value="${w.id}">${esc(w.displayName)}（${esc(w.employeeNo)}）· ${w.workStatus==='ON_DUTY'?'值班中':'休息中'}</option>`).join('')}</select></div><div class="form-field" style="margin-top:12px"><label for="review-note">审批说明（至少 10 个字）</label><textarea id="review-note" placeholder="填写批准原因或新的处理要求"></textarea></div>`,`<button class="button" data-action="close-modal">取消</button><button class="button primary" data-action="confirm-approve-transfer" data-id="${id}" ${choices.length?'':'disabled'}>确认并派遣</button>`);
    } catch(e){toast(e.message);}
  }
  function scrollChat(){const stream=$('#chat-stream');if(stream)stream.scrollTop=stream.scrollHeight;}
  async function run(fn) { try { await fn(); } catch(e) { toast(e.message); } }
  async function afterMutation(message) { closeModal(); await loadData(); render(); if(message)toast(message); }
  async function acceptTicket(id) { await api(`/service/tickets/${id}/accept`,{method:'POST'}); await afterMutation('工单已受理。'); }
  async function dispatchTicket(id) {
    const workerProfileId=Number($('input[name="dispatch-worker"]:checked')?.value); if(!workerProfileId){toast('请选择一名工作人员。');return;}
    const reason=$('#override-reason')?.value.trim()||'';
    await api(`/service/tickets/${id}/assign`,{method:'POST',body:{workerProfileId,overrideReason:reason||null}});
    await afterMutation('工单已派遣，路径和通知已保存。');
  }
  async function startWork(id) { await api(`/service/tickets/${id}/start`,{method:'POST'}); await afterMutation('已开始处理。'); }
  async function resolveTicket(id) { modal('提交处理结果',ticket(id)?.title||'',`<div class="form-field"><label for="resolution-input">处理过程和结果</label><textarea id="resolution-input" maxlength="10000" placeholder="说明问题原因、处理步骤和验证结果"></textarea></div>`,`<button class="button" data-action="close-modal">取消</button><button class="button primary" data-action="save-resolution" data-id="${id}">提交给客户确认</button>`); }
  async function saveResolution(id) { const resolution=$('#resolution-input')?.value.trim(); if(!resolution){toast('请填写处理结果。');return;} await api(`/service/tickets/${id}/resolve`,{method:'POST',body:{resolution}}); await afterMutation('处理结果已提交给客户。'); }
  function requestTransfer(id) { modal('申请工单转派',ticket(id)?.id||'',`<div class="form-field"><label for="transfer-reason">转派原因（至少 10 个字）</label><textarea id="transfer-reason" maxlength="1000" placeholder="说明无法完成的原因、已尝试的步骤和建议方向"></textarea></div>`,`<button class="button" data-action="close-modal">取消</button><button class="button primary" data-action="save-transfer" data-id="${id}">提交审核</button>`); }
  async function saveTransfer(id) { const reason=$('#transfer-reason')?.value.trim(); if(!reason||reason.length<10){toast('请填写至少 10 个字的转派原因。');return;} await api(`/service/tickets/${id}/transfer-requests`,{method:'POST',body:{reason}}); await afterMutation('转派申请已提交给客服。'); }
  async function reviewTransfer(id,approve) {
    const note=$('#review-note')?.value.trim(); if(!note||note.length<(approve?10:3)){toast(approve?'审批说明至少 10 个字。':'请填写退回原因。');return;}
    const body=approve?{targetWorkerId:Number($('#transfer-target')?.value),note}:{note};
    await api(`/service/transfer-requests/${id}/${approve?'approve':'reject'}`,{method:'POST',body});
    await afterMutation(approve?'转派申请已批准并重新派单。':'转派申请已退回。');
  }
  function rateTicket(id) { modal('服务评价',`请评价工单 ${ticket(id)?.id||''}`,`<div class="ticket-form"><div class="form-field"><label for="rate-attitude">服务态度</label><select id="rate-attitude"><option>5</option><option>4</option><option>3</option><option>2</option><option>1</option></select></div><div class="form-field"><label for="rate-speed">处理速度</label><select id="rate-speed"><option>5</option><option>4</option><option>3</option><option>2</option><option>1</option></select></div><div class="form-field"><label for="rate-result">解决效果</label><select id="rate-result"><option>5</option><option>4</option><option>3</option><option>2</option><option>1</option></select></div><div class="form-field full"><label for="rate-comment">补充意见</label><textarea id="rate-comment" maxlength="2000" placeholder="哪些地方做得好？还有什么可以改进？"></textarea></div></div>`,`<button class="button" data-action="close-modal">稍后评价</button><button class="button primary" data-action="save-rating" data-id="${id}">提交评价</button>`); }
  async function saveRating(id) { await api(`/service/tickets/${id}/rating`,{method:'POST',body:{attitude:Number($('#rate-attitude').value),speed:Number($('#rate-speed').value),result:Number($('#rate-result').value),comment:$('#rate-comment').value.trim()||null}}); await afterMutation('谢谢评价，服务流程已完成。'); }
  async function confirmDelivery(id) { await api(`/service/tickets/${id}/confirm-delivery`,{method:'POST'}); await afterMutation('已确认交付，请提交服务评价。'); }
  async function cancelTicket(id) { if(!confirm('确定取消这张工单吗？'))return; await api(`/service/tickets/${id}/cancel`,{method:'POST'}); await afterMutation('工单已取消。'); }
  async function createTicket() {
    const title=$('#new-title').value.trim(), description=$('#new-description').value.trim(); if(!title||!description)return;
    const result=await api('/service/tickets',{method:'POST',body:{title,description,categoryId:Number($('#new-category').value),difficulty:$('#new-difficulty').value,urgency:$('#new-urgency').value}});
    state.activeTicket=result.id; state.page='tickets'; await afterMutation(`工单已提交，编号 ${result.ticketNumber}。`);
  }
  async function sendChat() {
    const input=$('#chat-input'), content=input.value.trim(), current=ticket(state.activeTicket); if(!content||!current)return;
    await api(`/service/tickets/${current.apiId}/messages`,{method:'POST',body:{content}});
    await loadData(); const msgs=await api(`/service/tickets/${current.apiId}/messages`); const updated=ticket(current.apiId); updated.messages=msgs; render();
  }
  async function loadChatMessages(id) {
    const current=ticket(id); if(!current)return; state.activeTicket=current.apiId; current.messages=await api(`/service/tickets/${current.apiId}/messages`); state.page='chat'; render();
  }
  async function showNotifications() {
    const notice=await api('/service/notifications'); state.notifications=notice.items; state.unread=notice.unread; renderShell();
    const body=state.notifications.map(n=>`<article class="notice-item"><b>${esc(n.title)}</b><p>${esc(n.body)}</p><time>${esc(niceTime(n.createdAt))}</time>${n.readAt?'':` <button class="button small" data-action="read-notice" data-id="${n.id}">标为已读</button>`}</article>`).join('')||'<div class="empty-state">暂时没有通知</div>';
    modal('站内通知','状态变化和工单消息即时推送',body,`<button class="button" data-action="close-modal">关闭</button>`);
  }
  async function searchCustomer() {
    const value=$('#customer-search')?.value.trim(); if(!value){toast('请输入客户邮箱或完整手机号。');return;}
    const key=value.includes('@')?'email':'phone'; const rows=await api(`/service/customers/search?${key}=${encodeURIComponent(value)}`); state.customerMatches=rows; render();
  }
  async function customerHistory(customerId,displayName) {
    const rows=await api(`/service/customers/${customerId}/history`);
    modal(`${displayName} · 历史工单`,'账号匹配客户工单',rows.length?table(rows.map(fmtTicket)):'<div class="empty-state">该客户没有历史工单。</div>',`<button class="button" data-action="close-modal">关闭</button>`);
  }
  function openEmployeeForm() {
    modal('创建员工账号','系统会自动生成客服 KF 或工作人员 GZ 工号',`<form id="employee-form" class="ticket-form"><div class="form-field"><label for="employee-name">姓名</label><input id="employee-name" required maxlength="80"></div><div class="form-field"><label for="employee-type">角色</label><select id="employee-type"><option value="WORKER">工作人员</option><option value="SUPPORT">客服坐席</option></select></div><div class="form-field"><label for="employee-email">登录邮箱</label><input id="employee-email" type="email" required></div><div class="form-field"><label for="employee-phone">联系电话</label><input id="employee-phone" maxlength="32"></div><div class="form-field full"><label for="employee-password">初始密码（12 到 72 个字符）</label><input id="employee-password" type="password" minlength="12" required></div></form>`,`<button class="button" data-action="close-modal">取消</button><button class="button primary" data-action="save-employee">创建账号</button>`);
  }
  async function saveEmployee() {
    const form=$('#employee-form'); if(!form.reportValidity())return;
    const result=await api('/service/admin/employees',{method:'POST',body:{email:$('#employee-email').value.trim(),password:$('#employee-password').value,displayName:$('#employee-name').value.trim(),phone:$('#employee-phone').value.trim()||null,type:$('#employee-type').value}});
    await afterMutation(`已创建 ${result.displayName}，工号 ${result.employeeNo}。`);
  }
  function editSkills(index) {
    const employee=state.employees[index]; if(!employee)return;
    const selected=new Map((employee.skills||[]).map(s=>[s.categoryId,s.level]));
    modal(`配置技能 · ${employee.employeeNo}`,'勾选技能分类并设置 1 到 5 级技术能力',`<div class="skill-form">${state.categories.map(c=>`<div class="recommend-row"><label><input type="checkbox" name="skill-category" value="${c.id}" ${selected.has(c.id)?'checked':''}> ${esc(c.name)}</label><select data-skill-level="${c.id}">${[1,2,3,4,5].map(n=>`<option ${selected.get(c.id)===n?'selected':''} value="${n}">${n} 级</option>`).join('')}</select></div>`).join('')}</div>`,`<button class="button" data-action="close-modal">取消</button><button class="button primary" data-action="save-skills" data-id="${employee.id}">保存技能</button>`);
  }
  async function saveSkills(id) {
    const skills=$$('input[name="skill-category"]:checked').map(input=>({categoryId:Number(input.value),level:Number($(`[data-skill-level="${input.value}"]`).value)}));
    await api(`/service/admin/employees/${id}/skills`,{method:'PUT',body:skills}); await afterMutation('员工技能已更新。');
  }
  function editTemplate(id) {
    const current=state.templates.find(t=>String(t.id)===String(id)); if(!current)return;
    modal('编辑快捷回复模板','保存后客服工作台会显示新的模板内容',`<form id="template-form" data-id="${id}"><div class="form-field"><label for="template-name">模板名称</label><input id="template-name" maxlength="100" required value="${esc(current.name)}"></div><div class="form-field" style="margin-top:12px"><label for="template-category">适用类别</label><select id="template-category"><option value="">通用</option>${state.categories.map(c=>`<option value="${c.id}" ${current.categoryId===c.id?'selected':''}>${esc(c.name)}</option>`).join('')}</select></div><div class="form-field" style="margin-top:12px"><label for="template-content">内容</label><textarea id="template-content" maxlength="4000" required>${esc(current.content)}</textarea></div></form>`,`<button class="button" data-action="close-modal">取消</button><button class="button primary" data-action="save-template" data-id="${id}">保存</button>`);
  }
  function addTemplate() {
    modal('新建快捷回复模板','创建后客服可在会话里选择插入',`<form id="template-form"><div class="form-field"><label for="template-name">模板名称</label><input id="template-name" maxlength="100" required></div><div class="form-field" style="margin-top:12px"><label for="template-category">适用类别</label><select id="template-category"><option value="">通用</option>${state.categories.map(c=>`<option value="${c.id}">${esc(c.name)}</option>`).join('')}</select></div><div class="form-field" style="margin-top:12px"><label for="template-content">内容</label><textarea id="template-content" maxlength="4000" required></textarea></div></form>`,`<button class="button" data-action="close-modal">取消</button><button class="button primary" data-action="create-template">创建模板</button>`);
  }
  async function saveTemplate(id) {
    const form=$('#template-form'); if(!form.reportValidity())return;
    const body={name:$('#template-name').value.trim(),content:$('#template-content').value.trim(),categoryId:$('#template-category').value?Number($('#template-category').value):null,active:true};
    await api(`/service/admin/reply-templates/${id}`,{method:'PUT',body}); await afterMutation('模板已更新。');
  }
  async function createTemplate() {
    const form=$('#template-form'); if(!form.reportValidity())return;
    const body={name:$('#template-name').value.trim(),content:$('#template-content').value.trim(),categoryId:$('#template-category').value?Number($('#template-category').value):null};
    await api('/service/admin/reply-templates',{method:'POST',body}); await afterMutation('快捷回复模板已创建。');
  }
  async function addCategory() {
    const code=prompt('输入分类代码（英文大写或数字）'); if(!code)return;
    const name=prompt('输入分类名称'); if(!name)return;
    await api('/service/admin/categories',{method:'POST',body:{code:code.toUpperCase().trim(),name:name.trim()}}); await afterMutation('工单分类已添加。');
  }
  function connectNotifications() {
    if(!state.token||!('WebSocket' in window))return;
    clearTimeout(state.wsRetry);const protocol=location.protocol==='https:'?'wss:':'ws:'; const socket=new WebSocket(`${protocol}//${location.host}/ws`); state.ws=socket;
    socket.onopen=()=>{const status=$('#connection-status');if(status)status.innerHTML='<i></i>本机服务 · 正在连接通知';socket.send(`CONNECT\naccept-version:1.2\nheart-beat:10000,10000\nAuthorization:Bearer ${state.token}\n\n\u0000`);};
    socket.onmessage=event=>{
      const frame=String(event.data); if(frame.startsWith('CONNECTED')){clearInterval(state.pollTimer);state.pollTimer=null;const status=$('#connection-status');if(status)status.innerHTML='<i></i>本机服务 · 实时通知已连接';socket.send('SUBSCRIBE\nid:service-notifications\ndestination:/user/queue/notifications\nack:auto\n\n\u0000');return;}
      if(frame.startsWith('MESSAGE')){const body=frame.split('\n\n').slice(1).join('\n\n').replace(/\u0000+$/,'');let notice;try{notice=JSON.parse(body);}catch{return;}state.unread+=1;$('#notification-dot').hidden=false;toast(`${notice.title}：${notice.body}`);if(state.page==='chat'&&notice.ticketId){run(async()=>{await loadData();const t=state.tickets.find(x=>x.apiId===notice.ticketId);if(t){t.messages=await api(`/service/tickets/${t.apiId}/messages`);state.activeTicket=t.apiId;}render();});}else run(async()=>{await loadData();render();});}
    };
    socket.onclose=()=>{if(state.token){const status=$('#connection-status');if(status)status.innerHTML='<i></i>本机服务 · 轮询同步通知';if(!state.pollTimer)state.pollTimer=setInterval(()=>run(async()=>{const notice=await api('/service/notifications');state.notifications=notice.items;state.unread=notice.unread;renderShell();}),10000);clearTimeout(state.wsRetry);state.wsRetry=setTimeout(connectNotifications,3000);}};
    socket.onerror=()=>socket.close();
  }

  document.addEventListener('submit',event=>{
    if(event.target.id==='login-form'){event.preventDefault();run(async()=>{const error=$('#login-error');error.textContent='';try{await login($('#login-email').value.trim(),$('#login-password').value);}catch(e){error.textContent=e.message;}});}
    if(event.target.id==='create-form'){event.preventDefault();run(createTicket);}
    if(event.target.id==='chat-form'){event.preventDefault();run(sendChat);}
  });
  document.addEventListener('click',event=>{
    const demo=event.target.closest('[data-demo]'); if(demo){const [email,password]=DEMO[demo.dataset.demo];$('#login-email').value=email;$('#login-password').value=password;run(async()=>{try{await login(email,password);}catch(e){$('#login-error').textContent=e.message;}});return;}
    const page=event.target.closest('[data-page]'); if(page){event.preventDefault();state.page=page.dataset.page;if(state.page==='chat'){const selected=state.activeTicket||state.tickets[0]?.apiId;if(selected){run(()=>loadChatMessages(selected));return;}}render();return;}
    const button=event.target.closest('[data-action]'); if(!button)return;const {action,id}=button.dataset;
    const act=fn=>run(()=>fn(id));
    switch(action){
      case 'detail':act(openDetail);break;case 'accept':act(acceptTicket);break;case 'dispatch':act(openDispatch);break;case 'confirm-dispatch':act(dispatchTicket);break;case 'history':act(openHistory);break;case 'start-work':act(startWork);break;case 'resolve':act(resolveTicket);break;case 'save-resolution':act(saveResolution);break;case 'confirm-delivery':act(confirmDelivery);break;case 'rate':act(rateTicket);break;case 'save-rating':act(saveRating);break;case 'request-transfer':act(requestTransfer);break;case 'save-transfer':act(saveTransfer);break;case 'cancel':act(cancelTicket);break;
      case 'approve-transfer':run(()=>openTransferReview(id,true));break;case 'reject-transfer':run(()=>openTransferReview(id,false));break;case 'confirm-approve-transfer':run(()=>reviewTransfer(id,true));break;case 'confirm-reject-transfer':run(()=>reviewTransfer(id,false));break;case 'close-modal':closeModal();break;
      case 'select-chat':closeModal();run(()=>loadChatMessages(id));break;case 'customer-search':run(searchCustomer);break;case 'load-customer-history':run(()=>customerHistory(id,button.dataset.name||'客户'));break;
      case 'toggle-status':run(async()=>{const status=button.dataset.status==='ON_DUTY'?'OFF_DUTY':'ON_DUTY';await api(`/service/admin/employees/${id}/work-status`,{method:'PUT',body:{status}});await afterMutation('值班状态已更新。');});break;
      case 'add-employee':openEmployeeForm();break;case 'save-employee':run(saveEmployee);break;case 'edit-skills':editSkills(Number(button.dataset.index));break;case 'save-skills':run(()=>saveSkills(id));break;
      case 'add-template':addTemplate();break;case 'edit-template':editTemplate(id);break;case 'save-template':run(()=>saveTemplate(id));break;case 'create-template':run(createTemplate);break;case 'remove-template':run(async()=>{await api(`/service/admin/reply-templates/${id}`,{method:'DELETE'});await afterMutation('模板已停用。');});break;
      case 'read-notice':run(async()=>{await api(`/service/notifications/${id}/read`,{method:'POST'});await showNotifications();});break;case 'add-category':run(addCategory);break;
      case 'use-template':{const template=state.templates.find(t=>String(t.id)===$('#reply-template')?.value);if(template){$('#chat-input').value=template.content;$('#chat-input').focus();}break;}
      case 'insert-template':{const template=state.templates.find(t=>String(t.id)===$('#reply-template')?.value);if(template){$('#chat-input').value=template.content;$('#chat-input').focus();}break;}
    }
  });
  document.addEventListener('input',event=>{
    if(event.target.id==='ticket-search'){state.search=event.target.value;const pos=event.target.selectionStart;render();const input=$('#ticket-search');if(input){input.focus();input.setSelectionRange(pos,pos);}}
    if(event.target.id==='customer-search') state.customerQuery=event.target.value;
  });
  document.addEventListener('change',event=>{if(event.target.id==='ticket-filter'){state.status=event.target.value;render();}});
  $('#logout-button').addEventListener('click',()=>logout());
  $('#refresh-button').addEventListener('click',()=>run(async()=>{await refresh();toast('数据已刷新。');}));
  $('#notifications-button').addEventListener('click',()=>run(showNotifications));
  $('#modal-backdrop').addEventListener('click',event=>{if(event.target.id==='modal-backdrop')closeModal();});
  document.addEventListener('keydown',event=>{if(event.key==='Escape')closeModal();});
  $('#login-email').value=DEMO.customer[0];
  $('#login-password').value=DEMO.customer[1];
  if(state.token) run(async()=>{try{state.me=await api('/service/me');state.role=state.me.role;$('#auth-screen').hidden=true;$('#app-shell').hidden=false;await loadData();render();connectNotifications();}catch(e){$('#login-error').textContent=e.message;}});
})();
