create database if not exists rider_db;
create user if not exists 'rider_user'@'%' identified by 'rider_pass';
grant all privileges on rider_db.* to 'rider_user'@'%';
flush privileges;
