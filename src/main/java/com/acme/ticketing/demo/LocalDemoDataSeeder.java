package com.acme.ticketing.demo;

import com.acme.ticketing.auth.AccountRole;
import com.acme.ticketing.auth.User;
import com.acme.ticketing.auth.UserRepository;
import com.acme.ticketing.service.EmployeeProfile;
import com.acme.ticketing.service.EmployeeProfileRepository;
import com.acme.ticketing.service.EmployeeSkill;
import com.acme.ticketing.service.EmployeeSkillRepository;
import com.acme.ticketing.service.EmployeeType;
import com.acme.ticketing.service.ServiceCategory;
import com.acme.ticketing.service.ServiceCategoryRepository;
import com.acme.ticketing.service.ServiceMessage;
import com.acme.ticketing.service.ServiceMessageRepository;
import com.acme.ticketing.service.ServiceNotificationService;
import com.acme.ticketing.service.ServiceRating;
import com.acme.ticketing.service.ServiceRatingRepository;
import com.acme.ticketing.service.ServiceReplyTemplate;
import com.acme.ticketing.service.ServiceReplyTemplateRepository;
import com.acme.ticketing.service.ServiceTicket;
import com.acme.ticketing.service.ServiceTicketEvent;
import com.acme.ticketing.service.ServiceTicketEventRepository;
import com.acme.ticketing.service.ServiceTicketRepository;
import com.acme.ticketing.service.TicketAssignment;
import com.acme.ticketing.service.TicketAssignmentRepository;
import com.acme.ticketing.service.TicketDifficulty;
import com.acme.ticketing.service.TicketTransferRepository;
import com.acme.ticketing.service.TicketTransferRequest;
import com.acme.ticketing.service.TicketUrgency;
import java.util.Optional;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;

@Component
@Profile("local")
public class LocalDemoDataSeeder implements ApplicationRunner {
    private static final String CUSTOMER_EMAIL = "customer@local.test";
    private static final String CUSTOMER_PASSWORD = "CustomerLocal2026!";
    private static final String SUPPORT_EMAIL = "support@local.test";
    private static final String SUPPORT_PASSWORD = "SupportLocal2026!";
    private static final String WORKER_EMAIL = "worker@local.test";
    private static final String WORKER_PASSWORD = "WorkerLocal2026!";
    private static final String SECOND_WORKER_EMAIL = "worker2@local.test";
    private static final String SECOND_WORKER_PASSWORD = "Worker2Local2026!";
    private static final String SECOND_CUSTOMER_EMAIL = "wang@local.test";
    private static final String SECOND_CUSTOMER_PASSWORD = "CustomerLocal2026!";

    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final EmployeeProfileRepository employees;
    private final EmployeeSkillRepository skills;
    private final ServiceCategoryRepository categories;
    private final ServiceTicketRepository tickets;
    private final ServiceTicketEventRepository events;
    private final TicketAssignmentRepository assignments;
    private final TicketTransferRepository transfers;
    private final ServiceMessageRepository messages;
    private final ServiceRatingRepository ratings;
    private final ServiceReplyTemplateRepository templates;
    private final ServiceNotificationService notifications;

    public LocalDemoDataSeeder(UserRepository users, PasswordEncoder passwordEncoder,
            EmployeeProfileRepository employees, EmployeeSkillRepository skills,
            ServiceCategoryRepository categories, ServiceTicketRepository tickets,
            ServiceTicketEventRepository events, TicketAssignmentRepository assignments,
            TicketTransferRepository transfers, ServiceMessageRepository messages,
            ServiceRatingRepository ratings, ServiceReplyTemplateRepository templates,
            ServiceNotificationService notifications) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.employees = employees;
        this.skills = skills;
        this.categories = categories;
        this.tickets = tickets;
        this.events = events;
        this.assignments = assignments;
        this.transfers = transfers;
        this.messages = messages;
        this.ratings = ratings;
        this.templates = templates;
        this.notifications = notifications;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        User customer = ensureUser(CUSTOMER_EMAIL, CUSTOMER_PASSWORD, "林女士", AccountRole.CUSTOMER, "13800006721");
        User secondCustomer = ensureUser(SECOND_CUSTOMER_EMAIL, SECOND_CUSTOMER_PASSWORD, "王先生", AccountRole.CUSTOMER, "13900004350");
        User supportUser = ensureUser(SUPPORT_EMAIL, SUPPORT_PASSWORD, "周晓", AccountRole.SUPPORT, "13700001001");
        User workerUser = ensureUser(WORKER_EMAIL, WORKER_PASSWORD, "陈远", AccountRole.WORKER, "13600001001");
        User secondWorkerUser = ensureUser(SECOND_WORKER_EMAIL, SECOND_WORKER_PASSWORD, "李薇", AccountRole.WORKER, "13600001002");

        EmployeeProfile support = ensureEmployee(supportUser, EmployeeType.SUPPORT, "KF0001");
        EmployeeProfile worker = ensureEmployee(workerUser, EmployeeType.WORKER, "GZ0001");
        EmployeeProfile secondWorker = ensureEmployee(secondWorkerUser, EmployeeType.WORKER, "GZ0002");

        ServiceCategory repair = category("REPAIR");
        ServiceCategory complaint = category("COMPLAINT");
        ServiceCategory consultation = category("CONSULTATION");
        ServiceCategory other = category("OTHER");
        ensureSkill(worker, repair, 4);
        ensureSkill(worker, consultation, 3);
        ensureSkill(secondWorker, repair, 3);
        ensureSkill(secondWorker, complaint, 4);
        ensureSkill(secondWorker, other, 2);

        seedActiveTicket(customer, repair, support, worker);
        seedWaitingRatingTicket(customer, complaint, support, secondWorker);
        seedClosedTicket(customer, consultation, support, secondWorker);
        seedNewTicket(secondCustomer, other);
        seedAcceptedTicket(customer, repair, support);
        seedTransferTicket(customer, consultation, support, worker, secondWorker);
        ensureTemplates(supportUser, repair, complaint);
    }

    private User ensureUser(String email, String password, String name, AccountRole role, String phone) {
        return users.findByEmail(email).map(existing -> {
            if (existing.getRole() != role) {
                throw new IllegalStateException("Local demo email has the wrong role: " + email);
            }
            return existing;
        }).orElseGet(() -> users.saveAndFlush(new User(email, passwordEncoder.encode(password), name, role, phone)));
    }

    private EmployeeProfile ensureEmployee(User user, EmployeeType type, String employeeNo) {
        return employees.findByUser_Id(user.getId()).map(existing -> {
            if (existing.getType() != type || !employeeNo.equals(existing.getEmployeeNo())) {
                throw new IllegalStateException("Local demo employee profile does not match " + user.getEmail());
            }
            return existing;
        }).orElseGet(() -> {
            EmployeeProfile profile = new EmployeeProfile(user, type);
            profile.setEmployeeNo(employeeNo);
            return employees.saveAndFlush(profile);
        });
    }

    private ServiceCategory category(String code) {
        return categories.findByCode(code).orElseThrow(() -> new IllegalStateException("Missing seeded category " + code));
    }

    private void ensureSkill(EmployeeProfile employee, ServiceCategory category, int level) {
        if (skills.findByEmployee_IdAndCategory_Id(employee.getId(), category.getId()).isEmpty()) {
            skills.save(new EmployeeSkill(employee, category, level));
        }
    }

    private Optional<ServiceTicket> existing(String number) {
        return tickets.findByTicketNumber(number);
    }

    private ServiceTicket newTicket(String number, User customer, ServiceCategory category, String title,
                                    String description, TicketDifficulty difficulty, TicketUrgency urgency) {
        return tickets.saveAndFlush(new ServiceTicket(number, customer, category, title, description, difficulty, urgency));
    }

    private void seedActiveTicket(User customer, ServiceCategory category, EmployeeProfile support, EmployeeProfile worker) {
        String number = "GD20260924000008";
        if (existing(number).isPresent()) return;
        ServiceTicket ticket = newTicket(number, customer, category, "工作站无法连接内部网络",
                "今日上午开始无法连接办公网络，重启路由器和工作站后仍未恢复。", TicketDifficulty.MEDIUM, TicketUrgency.HIGH);
        event(ticket, customer, "CREATED", null, "客户提交设备故障工单，系统自动生成编号。");
        ticket.accept(support);
        event(ticket, support.getUser(), "ACCEPTED", "NEW", "客服周晓（KF0001）完成受理。");
        ticket.assign(support, worker);
        assignment(ticket, support, worker, 52, 2, null);
        event(ticket, support.getUser(), "ASSIGNED", "ACCEPTED", "首次派遣给陈远（GZ0001），技能等级 4。");
        ticket.startWork();
        event(ticket, worker.getUser(), "WORK_STARTED", "ASSIGNED", "工作人员陈远开始排查网络连接。");
        tickets.save(ticket);
        messages.save(new ServiceMessage(ticket, support.getUser(), "您好，我是客服周晓，工号 KF0001。我已记录您的网络故障，正在安排同事排查。"));
        messages.save(new ServiceMessage(ticket, customer, "好的，故障从早上 9 点左右开始。"));
        messages.save(new ServiceMessage(ticket, worker.getUser(), "我已开始检查网络链路，稍后会在这里同步处理进度。"));
        notifications.send(customer, ticket, "工单正在处理中", "工作人员陈远（GZ0001）已开始排查您的网络故障。");
    }

    private void seedWaitingRatingTicket(User customer, ServiceCategory category, EmployeeProfile support, EmployeeProfile worker) {
        String number = "GD20260924000011";
        if (existing(number).isPresent()) return;
        ServiceTicket ticket = newTicket(number, customer, category, "反馈上次维修后设备偶尔掉线",
                "希望核查上次维护后的网络稳定性。", TicketDifficulty.EASY, TicketUrgency.NORMAL);
        event(ticket, customer, "CREATED", null, "客户提交投诉建议工单。");
        ticket.accept(support);
        event(ticket, support.getUser(), "ACCEPTED", "NEW", "客服周晓（KF0001）已受理。");
        ticket.assign(support, worker);
        assignment(ticket, support, worker, 48, 1, null);
        event(ticket, support.getUser(), "ASSIGNED", "ACCEPTED", "首次派遣给李薇（GZ0002）。");
        ticket.startWork();
        event(ticket, worker.getUser(), "WORK_STARTED", "ASSIGNED", "李薇开始核对维修记录。");
        ticket.submitResolution("已更换老化网线并观察 30 分钟，网络连接稳定。");
        event(ticket, worker.getUser(), "RESOLUTION_SUBMITTED", "IN_PROGRESS", "已更换老化网线并观察 30 分钟。");
        ticket.setStatus(com.acme.ticketing.service.ServiceTicketStatus.WAITING_RATING);
        event(ticket, customer, "DELIVERY_CONFIRMED", "WAITING_ACCEPTANCE", "客户已确认交付，等待服务评价。");
        tickets.save(ticket);
        notifications.send(customer, ticket, "待评价提醒", "工单已交付，请评价服务态度、处理速度和解决效果。");
    }

    private void seedClosedTicket(User customer, ServiceCategory category, EmployeeProfile support, EmployeeProfile worker) {
        String number = "GD20260923000072";
        if (existing(number).isPresent()) return;
        ServiceTicket ticket = newTicket(number, customer, category, "咨询设备保修范围",
                "确认显示器的保修期限和送修方式。", TicketDifficulty.EASY, TicketUrgency.NORMAL);
        event(ticket, customer, "CREATED", null, "客户提交业务咨询工单。");
        ticket.accept(support);
        event(ticket, support.getUser(), "ACCEPTED", "NEW", "客服许宁（KF0002）完成受理。");
        ticket.assign(support, worker);
        assignment(ticket, support, worker, 50, 1, null);
        event(ticket, support.getUser(), "ASSIGNED", "ACCEPTED", "首次派遣给李薇（GZ0002）。");
        ticket.startWork();
        event(ticket, worker.getUser(), "WORK_STARTED", "ASSIGNED", "工作人员开始查询保修政策。");
        ticket.submitResolution("显示器在保修期内，可携设备凭证到服务点办理。");
        event(ticket, worker.getUser(), "RESOLUTION_SUBMITTED", "IN_PROGRESS", "说明保修范围和送修流程。");
        ticket.setStatus(com.acme.ticketing.service.ServiceTicketStatus.CLOSED);
        event(ticket, customer, "RATED", "WAITING_RATING", "服务态度 5 分，处理速度 5 分，解决效果 5 分。");
        tickets.save(ticket);
        ratings.save(new ServiceRating(ticket, customer, 5, 5, 5, "回复清楚，处理及时。"));
    }

    private void seedNewTicket(User customer, ServiceCategory category) {
        String number = "GD20260924000013";
        if (existing(number).isPresent()) return;
        ServiceTicket ticket = newTicket(number, customer, category, "申请恢复项目空间访问权限",
                "新同事需要加入项目空间，请协助检查权限。", TicketDifficulty.EASY, TicketUrgency.NORMAL);
        event(ticket, customer, "CREATED", null, "客户提交账号权限申请。");
    }

    private void seedAcceptedTicket(User customer, ServiceCategory category, EmployeeProfile support) {
        String number = "GD20260924000014";
        if (existing(number).isPresent()) return;
        ServiceTicket ticket = newTicket(number, customer, category, "会议室投影仪无法显示画面",
                "投影仪已开机但显示无信号。", TicketDifficulty.HARD, TicketUrgency.HIGH);
        event(ticket, customer, "CREATED", null, "客户提交设备故障工单。");
        ticket.accept(support);
        event(ticket, support.getUser(), "ACCEPTED", "NEW", "客服周晓（KF0001）已受理，等待派遣。");
        tickets.save(ticket);
    }

    private void seedTransferTicket(User customer, ServiceCategory category, EmployeeProfile support,
                                   EmployeeProfile worker, EmployeeProfile replacement) {
        String number = "GD20260924000006";
        if (existing(number).isPresent()) return;
        ServiceTicket ticket = newTicket(number, customer, category, "申请添加新成员到项目空间",
                "需要将两位新同事加入项目组。", TicketDifficulty.EASY, TicketUrgency.NORMAL);
        event(ticket, customer, "CREATED", null, "客户提交成员权限工单。");
        ticket.accept(support);
        event(ticket, support.getUser(), "ACCEPTED", "NEW", "客服已受理。");
        ticket.assign(support, worker);
        assignment(ticket, support, worker, 54, 3, null);
        event(ticket, support.getUser(), "ASSIGNED", "ACCEPTED", "首次派遣给陈远（GZ0001）。");
        ticket.startWork();
        event(ticket, worker.getUser(), "WORK_STARTED", "ASSIGNED", "工作人员已查看权限配置要求。");
        tickets.save(ticket);
        transfers.save(new TicketTransferRequest(ticket, worker,
                "客户要求今天内完成，但我当前正在处理两个高优先级任务，建议转给账号权限方向同事。"));
        event(ticket, worker.getUser(), "TRANSFER_REQUESTED", "GZ0001", "请求转给账号权限方向同事处理。");
        notifications.send(support.getUser(), ticket, "转派申请待审核", "陈远（GZ0001）申请转派，请安排替代工作人员。");
    }

    private void assignment(ServiceTicket ticket, EmployeeProfile support, EmployeeProfile worker,
                            int score, int workload, String reason) {
        assignments.save(new TicketAssignment(ticket, support, worker, support.getUser(), score, workload, reason));
    }

    private void event(ServiceTicket ticket, User actor, String type, String oldValue, String newValue) {
        events.save(new ServiceTicketEvent(ticket, actor, type, oldValue, newValue));
    }

    private void ensureTemplates(User createdBy, ServiceCategory repair, ServiceCategory complaint) {
        if (templates.findByActiveTrueOrderByNameAsc().stream().anyMatch(template -> "已收到反馈".equals(template.getName()))) return;
        templates.save(new ServiceReplyTemplate("已收到反馈",
                "您好，我们已收到您的反馈，客服工号 KF0001 会持续跟进处理进度。", null, createdBy));
        templates.save(new ServiceReplyTemplate("正在安排处理",
                "您好，您的工单已进入处理队列，我们正在为您安排合适的工作人员。", null, createdBy));
        templates.save(new ServiceReplyTemplate("请补充问题信息",
                "为帮助我们更快定位问题，请补充问题发生时间、设备型号以及您已尝试的处理方式。", repair, createdBy));
        templates.save(new ServiceReplyTemplate("投诉反馈已登记",
                "您好，您的投诉已登记，我们会在工单中更新处理进度。", complaint, createdBy));
    }
}
