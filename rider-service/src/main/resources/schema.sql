create table if not exists rider (
    id bigint not null auto_increment,
    version bigint not null,
    name varchar(255) not null,
    phone varchar(10) not null,
    zone varchar(3) not null,
    vehicle_type enum ('BIKE', 'SCOOTER', 'VAN') not null,
    status enum ('ACTIVE', 'OFFLINE') not null,
    max_active_orders int not null,
    primary key (id),
    constraint uk_rider_phone unique (phone)
);

create table if not exists rider_availability (
    id bigint not null auto_increment,
    rider_id bigint not null,
    date date not null,
    slot enum ('MORNING', 'AFTERNOON', 'EVENING') not null,
    primary key (id),
    constraint unique_rider_id_date_slot unique (rider_id, date, slot),
    constraint fk_rider_availability_rider foreign key (rider_id) references rider (id)
);

create table if not exists assignment (
    id bigint not null auto_increment,
    order_no varchar(255) not null,
    rider_id bigint not null,
    status enum ('ACTIVE', 'CLOSED') not null,
    assigned_at datetime(6) not null,
    closed_at datetime(6) null,
    primary key (id),
    constraint uk_assignment_order_no unique (order_no),
    constraint fk_assignment_rider foreign key (rider_id) references rider (id),
    index idx_assignment_rider_status (rider_id, status)
);

create table if not exists processed_message (
    message_id varchar(255) not null,
    processed_at datetime(6) not null,
    rider_id bigint null,
    primary key (message_id)
);
