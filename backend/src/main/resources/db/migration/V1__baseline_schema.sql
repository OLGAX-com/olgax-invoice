create table audit_logs (
    created_at datetime(6) not null,
    id bigint not null auto_increment,
    organization_id bigint not null,
    user_id bigint,
    verification_result varchar(30),
    ip_address varchar(45),
    action varchar(100) not null,
    target_entity varchar(100),
    target_id varchar(100),
    device_info varchar(500),
    location varchar(255),
    primary key (id)
) engine = InnoDB;
create table cash_flow_forecasts (
    confidence_lower decimal(19, 4),
    confidence_upper decimal(19, 4),
    projected_inflow decimal(19, 4) not null,
    projected_outflow decimal(19, 4) not null,
    target_date date not null,
    forecast_run_date datetime(6) not null,
    id bigint not null auto_increment,
    organization_id bigint not null,
    primary key (id)
) engine = InnoDB;
create table clients (
    late_payment_count integer not null,
    created_at datetime(6) not null,
    id bigint not null auto_increment,
    organization_id bigint not null,
    portal_user_id bigint,
    phone varchar(50),
    tax_no varchar(100),
    name varchar(200) not null,
    address varchar(1000),
    email varchar(255),
    primary key (id)
) engine = InnoDB;
create table discounts (
    is_active bit not null,
    min_amount decimal(19, 4),
    min_quantity integer,
    valid_from date,
    valid_to date,
    value decimal(19, 4) not null,
    id bigint not null auto_increment,
    organization_id bigint not null,
    name varchar(150) not null,
    type enum ('FLAT', 'PERCENTAGE', 'QUANTITY', 'EARLY_PAYMENT') not null,
    primary key (id)
) engine = InnoDB;
create table expenses (
    amount decimal(19, 4) not null,
    expense_date date not null,
    ocr_confidence_score decimal(7, 4),
    requires_manual_check bit not null,
    created_at datetime(6) not null,
    id bigint not null auto_increment,
    organization_id bigint not null,
    category varchar(100),
    vendor varchar(200),
    receipt_image_url varchar(1000),
    notes TEXT,
    ocr_raw_text TEXT,
    primary key (id)
) engine = InnoDB;
create table financial_summary_cache (
    calculated_date date not null,
    daily_expense decimal(19, 4) not null,
    daily_revenue decimal(19, 4) not null,
    id bigint not null auto_increment,
    organization_id bigint not null,
    ai_insight_summary TEXT,
    primary key (id)
) engine = InnoDB;
create table invoice_items (
    line_total decimal(19, 4) not null,
    quantity integer not null,
    unit_price decimal(19, 4) not null,
    id bigint not null auto_increment,
    invoice_id bigint not null,
    pricing_item_id bigint,
    description varchar(1000) not null,
    primary key (id)
) engine = InnoDB;
create table invoices (
    amount_paid decimal(19, 4) not null,
    discount_total decimal(19, 4) not null,
    due_date date not null,
    grand_total decimal(19, 4) not null,
    issue_date date not null,
    subtotal decimal(19, 4) not null,
    tax_rate decimal(9, 4),
    tax_total decimal(19, 4) not null,
    client_id bigint not null,
    created_at datetime(6) not null,
    id bigint not null auto_increment,
    organization_id bigint not null,
    quotation_id bigint,
    invoice_number varchar(100) not null,
    hash_signature varchar(128),
    discount_label varchar(150),
    tax_label varchar(150),
    notes TEXT,
    status enum (
        'DRAFT',
        'SENT',
        'PARTIALLY_PAID',
        'PAID',
        'OVERDUE',
        'CANCELLED'
    ) not null,
    primary key (id)
) engine = InnoDB;
create table login_attempts (
    face_required bit not null,
    risk_score integer not null,
    attempted_at datetime(6) not null,
    id bigint not null auto_increment,
    user_id bigint,
    ip_address varchar(45),
    outcome varchar(50),
    email_entered varchar(255) not null,
    location varchar(255),
    risk_level enum ('LOW', 'HIGH') not null,
    verification_result enum ('PASSED', 'FAILED', 'NOT_REQUIRED') not null,
    primary key (id)
) engine = InnoDB;
create table notification_alerts (
    is_read bit not null,
    client_id bigint,
    created_at datetime(6) not null,
    id bigint not null auto_increment,
    organization_id bigint not null,
    user_id bigint,
    title varchar(200) not null,
    message TEXT not null,
    type enum (
        'PAYMENT_REMINDER',
        'SECURITY_ALERT',
        'ANOMALY_ALERT',
        'INVOICE_SENT'
    ) not null,
    primary key (id)
) engine = InnoDB;
create table organizations (
    currency varchar(3),
    created_at datetime(6) not null,
    id bigint not null auto_increment,
    phone varchar(50),
    timezone varchar(80),
    tax_id varchar(100),
    name varchar(200) not null,
    address varchar(1000),
    logo_url varchar(1000),
    email varchar(255),
    bank_details tinytext,
    primary key (id)
) engine = InnoDB;
create table payments (
    amount decimal(19, 4) not null,
    is_anomaly bit not null,
    id bigint not null auto_increment,
    invoice_id bigint,
    organization_id bigint not null,
    original_payment_id bigint,
    payment_date datetime(6) not null,
    refund_reason varchar(500),
    anomaly_reason varchar(1000),
    gateway_reference varchar(255),
    gateway_reference_evidence varchar(255),
    notes TEXT,
    payment_method enum ('CASH', 'BANK_TRANSFER', 'STRIPE', 'PAYPAL') not null,
    status enum (
        'COMPLETED',
        'PARTIAL',
        'PENDING',
        'FAILED',
        'REFUNDED'
    ) not null,
    primary key (id)
) engine = InnoDB;
create table pricing_items (
    base_price decimal(19, 4) not null,
    is_active bit not null,
    id bigint not null auto_increment,
    organization_id bigint not null,
    unit varchar(50),
    name varchar(200) not null,
    description varchar(1000),
    primary key (id)
) engine = InnoDB;
create table quotation_items (
    line_total decimal(19, 4) not null,
    quantity integer not null,
    unit_price decimal(19, 4) not null,
    id bigint not null auto_increment,
    pricing_item_id bigint,
    quotation_id bigint not null,
    description varchar(1000) not null,
    primary key (id)
) engine = InnoDB;
create table quotations (
    discount_total decimal(19, 4) not null,
    grand_total decimal(19, 4) not null,
    issue_date date not null,
    subtotal decimal(19, 4) not null,
    tax_rate decimal(9, 4),
    tax_total decimal(19, 4) not null,
    valid_until date,
    client_id bigint not null,
    id bigint not null auto_increment,
    organization_id bigint not null,
    quotation_number varchar(100) not null,
    discount_label varchar(150),
    tax_label varchar(150),
    notes TEXT,
    status enum ('DRAFT', 'SENT', 'ACCEPTED', 'REJECTED', 'CONVERTED') not null,
    primary key (id)
) engine = InnoDB;
create table reminder_rules (
    days_before_due integer not null,
    enabled bit not null,
    first_overdue_after_days integer not null,
    minimum_balance decimal(19, 4) not null,
    repeat_every_days integer not null,
    id bigint not null auto_increment,
    organization_id bigint not null,
    updated_at datetime(6) not null,
    primary key (id)
) engine = InnoDB;
create table taxes (
    is_default bit not null,
    rate decimal(9, 4) not null,
    id bigint not null auto_increment,
    organization_id bigint not null,
    name varchar(150) not null,
    primary key (id)
) engine = InnoDB;
create table trusted_devices (
    is_trusted bit not null,
    first_seen_at datetime(6) not null,
    id bigint not null auto_increment,
    last_used_at datetime(6),
    user_id bigint not null,
    last_ip varchar(45),
    device_fingerprint varchar(255) not null,
    device_name varchar(255),
    last_location varchar(255),
    primary key (id)
) engine = InnoDB;
create table users (
    email_verified bit not null,
    face_enrolled bit not null,
    otp_code varchar(6),
    created_at datetime(6) not null,
    id bigint not null auto_increment,
    last_login_at datetime(6),
    organization_id bigint not null,
    otp_expiry datetime(6),
    reset_token_expiry datetime(6),
    phone varchar(50),
    full_name varchar(210) not null,
    email varchar(255) not null,
    face_embedding_encrypted TEXT,
    password_hash varchar(255) not null,
    reset_token_hash varchar(255),
    role enum ('ADMIN', 'MANAGER', 'CLIENT') not null,
    status enum ('ACTIVE', 'LOCKED') not null,
    primary key (id)
) engine = InnoDB;
alter table clients
add constraint UK_ntdeohtofuhieejrkaitbwy4r unique (portal_user_id);
alter table invoices
add constraint UK_dc2prsg490aygsu2hj73tr53x unique (quotation_id);
alter table invoices
add constraint UK_l1x55mfsay7co0r3m9ynvipd5 unique (invoice_number);
create index idx_payment_org_reference on payments (organization_id, gateway_reference);
create index idx_payment_org_anomaly_status on payments (organization_id, is_anomaly, status);
alter table payments
add constraint UK_9v7e32gxe6xobw4amlnq8pr7k unique (gateway_reference);
alter table quotations
add constraint UK_9kbnjdxcf5d7qxwy80ple68bh unique (quotation_number);
alter table reminder_rules
add constraint uk_reminder_rule_organization unique (organization_id);
alter table users
add constraint uk_users_email_role unique (email, role);
alter table audit_logs
add constraint FKo4xxts76i2fpxr7vkq0colatv foreign key (organization_id) references organizations (id);
alter table audit_logs
add constraint FKjs4iimve3y0xssbtve5ysyef0 foreign key (user_id) references users (id);
alter table cash_flow_forecasts
add constraint FK3wm4u69p7xudjabs51ubsgjx0 foreign key (organization_id) references organizations (id);
alter table clients
add constraint FKqtabsk1bran5vu6akf0t5im81 foreign key (organization_id) references organizations (id);
alter table clients
add constraint FK456o2pr87atxwaadr6l26w97k foreign key (portal_user_id) references users (id);
alter table discounts
add constraint FKdt5niepry8cqgubv1sgf53fum foreign key (organization_id) references organizations (id);
alter table expenses
add constraint FKe4peqip5qxokcv3avooa01bnn foreign key (organization_id) references organizations (id);
alter table financial_summary_cache
add constraint FK1px0hjcmuq0ooqoil6hw2uflm foreign key (organization_id) references organizations (id);
alter table invoice_items
add constraint FK46ae0lhu1oqs7cv91fn6y9n7w foreign key (invoice_id) references invoices (id);
alter table invoice_items
add constraint FK1p2chodh2o8n21x6h5pwvr7n0 foreign key (pricing_item_id) references pricing_items (id);
alter table invoices
add constraint FK9ioqm804urbgy986pdtwqtl0x foreign key (client_id) references clients (id);
alter table invoices
add constraint FKjxvtmkdg1rgjdqnoqho4q9a5l foreign key (organization_id) references organizations (id);
alter table invoices
add constraint FK6k1rqlmxdckjxksw8k3y3clq4 foreign key (quotation_id) references quotations (id);
alter table login_attempts
add constraint FKtg9vhke4mlf5vij2rcvfk2dg2 foreign key (user_id) references users (id);
alter table notification_alerts
add constraint FKbottxeb107jqltch1l1ger6c7 foreign key (client_id) references clients (id);
alter table notification_alerts
add constraint FK1j957ctmpw3yfm9oc45pubjq5 foreign key (organization_id) references organizations (id);
alter table notification_alerts
add constraint FKo5bs59nvspqtb2r1cseybsly6 foreign key (user_id) references users (id);
alter table payments
add constraint FKrbqec6be74wab8iifh8g3i50i foreign key (invoice_id) references invoices (id);
alter table payments
add constraint FKef0yupohx30lw61gr8n57jlr0 foreign key (organization_id) references organizations (id);
alter table payments
add constraint FKp43c4k8cbult39sht46l07hu2 foreign key (original_payment_id) references payments (id);
alter table pricing_items
add constraint FKqu22hs3d6ak36rb8wd44n4sxk foreign key (organization_id) references organizations (id);
alter table quotation_items
add constraint FK9tmi6ewvtm6k9s5q587s28rfd foreign key (pricing_item_id) references pricing_items (id);
alter table quotation_items
add constraint FK7y587hckcncga8qtka1i06cbp foreign key (quotation_id) references quotations (id);
alter table quotations
add constraint FKn8qu972xetsfvcj0atbsbxj6t foreign key (client_id) references clients (id);
alter table quotations
add constraint FK6hr0r75acsouqyv6qy3adlaar foreign key (organization_id) references organizations (id);
alter table reminder_rules
add constraint FKkvappvwsqyr37sg34yf13f3eu foreign key (organization_id) references organizations (id);
alter table taxes
add constraint FK9xr5i3iask3tn85ex0n43u3q1 foreign key (organization_id) references organizations (id);
alter table trusted_devices
add constraint FK4usfnuew32oxr41qn5xlp34hk foreign key (user_id) references users (id);
alter table users
add constraint FKqpugllwvyv37klq7ft9m8aqxk foreign key (organization_id) references organizations (id);