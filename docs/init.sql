-- Schema tham chieu main e64ba2d, dong bo den Flyway V31.
-- Chi khoi tao database moi; database ung dung hien huu nang cap bang Flyway.
-- Nhom bang va use case: xem docs/Nhom_Bang_Va_Use_Case.md

CREATE DATABASE IF NOT EXISTS bluemoon_reference CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
USE bluemoon_reference;


/*!40101 SET @OLD_CHARACTER_SET_CLIENT=@@CHARACTER_SET_CLIENT */;
/*!40101 SET @OLD_CHARACTER_SET_RESULTS=@@CHARACTER_SET_RESULTS */;
/*!40101 SET @OLD_COLLATION_CONNECTION=@@COLLATION_CONNECTION */;
/*!50503 SET NAMES utf8mb4 */;
/*!40103 SET @OLD_TIME_ZONE=@@TIME_ZONE */;
/*!40103 SET TIME_ZONE='+00:00' */;
/*!40014 SET @OLD_UNIQUE_CHECKS=@@UNIQUE_CHECKS, UNIQUE_CHECKS=0 */;
/*!40014 SET @OLD_FOREIGN_KEY_CHECKS=@@FOREIGN_KEY_CHECKS, FOREIGN_KEY_CHECKS=0 */;
/*!40101 SET @OLD_SQL_MODE=@@SQL_MODE, SQL_MODE='NO_AUTO_VALUE_ON_ZERO' */;
/*!40111 SET @OLD_SQL_NOTES=@@SQL_NOTES, SQL_NOTES=0 */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `apartment_occupancies` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `apartment_id` bigint NOT NULL,
  `household_id` bigint NOT NULL,
  `start_month` date DEFAULT NULL,
  `end_month` date DEFAULT NULL,
  `head_resident_id` bigint DEFAULT NULL,
  `area_snapshot` decimal(10,2) NOT NULL,
  `created_at` timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `ix_occupancy_apartment` (`apartment_id`,`start_month`,`end_month`),
  KEY `ix_occupancy_household` (`household_id`),
  CONSTRAINT `fk_occupancy_apartment` FOREIGN KEY (`apartment_id`) REFERENCES `apartments` (`id`),
  CONSTRAINT `fk_occupancy_household` FOREIGN KEY (`household_id`) REFERENCES `households` (`id`),
  CONSTRAINT `ck_occupancy_months` CHECK (((`end_month` is null) or (`start_month` is null) or (`end_month` >= `start_month`)))
) ENGINE=InnoDB AUTO_INCREMENT=8 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `apartments` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `code` varchar(32) NOT NULL,
  `floor` smallint NOT NULL,
  `area` decimal(10,2) NOT NULL,
  `status` varchar(16) NOT NULL,
  `version` bigint NOT NULL DEFAULT '0',
  `created_at` datetime(6) NOT NULL,
  `updated_at` datetime(6) NOT NULL,
  `apartment_number` varchar(32) DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_apartments_code` (`code`),
  UNIQUE KEY `uk_apartments_number` (`apartment_number`),
  KEY `ix_apartments_status_floor_id` (`status`,`floor`,`id`),
  CONSTRAINT `ck_apartments_area` CHECK ((`area` > 0)),
  CONSTRAINT `ck_apartments_floor` CHECK ((`floor` between 1 and 100)),
  CONSTRAINT `ck_apartments_status` CHECK ((`status` in (_utf8mb4'ACTIVE',_utf8mb4'MAINTENANCE'))),
  CONSTRAINT `ck_apartments_v11_values` CHECK (((`floor` between 6 and 30) and (`area` between 40 and 350)))
) ENGINE=InnoDB AUTO_INCREMENT=5 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `collection_periods` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `period_month` date DEFAULT NULL,
  `starts_on` date DEFAULT NULL,
  `ends_on` date DEFAULT NULL,
  PRIMARY KEY (`id`)
) ENGINE=InnoDB AUTO_INCREMENT=4 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `fee_types` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `code` varchar(50) NOT NULL,
  `name` varchar(120) NOT NULL,
  `mandatory` tinyint(1) NOT NULL,
  `calculation_method` varchar(20) NOT NULL,
  `unit_price` decimal(15,2) DEFAULT NULL,
  `active` tinyint(1) NOT NULL DEFAULT '1',
  PRIMARY KEY (`id`),
  UNIQUE KEY `code` (`code`)
) ENGINE=InnoDB AUTO_INCREMENT=8 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `fees` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `fee_type_id` bigint NOT NULL,
  `collection_period_id` bigint NOT NULL,
  `name` varchar(160) NOT NULL,
  `due_date` date DEFAULT NULL,
  `unit_price` decimal(15,2) DEFAULT NULL,
  `description` varchar(500) DEFAULT NULL,
  `published` tinyint(1) NOT NULL DEFAULT '0',
  PRIMARY KEY (`id`),
  KEY `fk_fees_type` (`fee_type_id`),
  KEY `fk_fees_period` (`collection_period_id`),
  CONSTRAINT `fk_fees_period` FOREIGN KEY (`collection_period_id`) REFERENCES `collection_periods` (`id`),
  CONSTRAINT `fk_fees_type` FOREIGN KEY (`fee_type_id`) REFERENCES `fee_types` (`id`)
) ENGINE=InnoDB AUTO_INCREMENT=4 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `household_code_counter` (
  `id` int NOT NULL,
  `last_number` bigint NOT NULL,
  PRIMARY KEY (`id`),
  CONSTRAINT `ck_household_code_counter_singleton` CHECK (((`id` = 1) and (`last_number` >= 0)))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `household_fees` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `fee_id` bigint NOT NULL,
  `household_id` bigint NOT NULL,
  `area_snapshot` decimal(10,2) NOT NULL,
  `unit_price_snapshot` decimal(15,2) NOT NULL,
  `amount` decimal(19,2) NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_household_fee` (`fee_id`,`household_id`),
  KEY `fk_household_fee_household` (`household_id`),
  CONSTRAINT `fk_household_fee_fee` FOREIGN KEY (`fee_id`) REFERENCES `fees` (`id`),
  CONSTRAINT `fk_household_fee_household` FOREIGN KEY (`household_id`) REFERENCES `households` (`id`)
) ENGINE=InnoDB AUTO_INCREMENT=9 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `households` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `code` varchar(32) NOT NULL,
  `apartment_id` bigint NOT NULL,
  `head_resident_id` bigint DEFAULT NULL,
  `status` varchar(16) NOT NULL,
  `started_on` date DEFAULT NULL,
  `ended_on` date DEFAULT NULL,
  `note` varchar(500) DEFAULT NULL,
  `version` bigint NOT NULL DEFAULT '0',
  `created_at` datetime(6) NOT NULL,
  `updated_at` datetime(6) NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_households_code` (`code`),
  KEY `ix_households_apartment_status_id` (`apartment_id`,`status`,`id`),
  KEY `ix_households_head_resident` (`head_resident_id`),
  KEY `fk_households_head_member` (`head_resident_id`,`id`),
  CONSTRAINT `fk_households_apartment` FOREIGN KEY (`apartment_id`) REFERENCES `apartments` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT `fk_households_head_member` FOREIGN KEY (`head_resident_id`, `id`) REFERENCES `residents` (`id`, `household_id`) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT `ck_households_active` CHECK (((`status` <> _utf8mb4'ACTIVE') or ((`head_resident_id` is not null) and (`started_on` is not null) and (`ended_on` is null)))),
  CONSTRAINT `ck_households_dates` CHECK (((`ended_on` is null) or ((`started_on` is not null) and (`ended_on` >= `started_on`)))),
  CONSTRAINT `ck_households_status` CHECK ((`status` in (_utf8mb4'DRAFT',_utf8mb4'ACTIVE',_utf8mb4'INACTIVE')))
) ENGINE=InnoDB AUTO_INCREMENT=5 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `mandatory_fee_months` (
  `fee_type_id` bigint NOT NULL,
  `period_month` date NOT NULL,
  `fee_id` bigint NOT NULL,
  PRIMARY KEY (`fee_type_id`,`period_month`),
  UNIQUE KEY `fee_id` (`fee_id`),
  CONSTRAINT `mandatory_fee_months_ibfk_1` FOREIGN KEY (`fee_type_id`) REFERENCES `fee_types` (`id`),
  CONSTRAINT `mandatory_fee_months_ibfk_2` FOREIGN KEY (`fee_id`) REFERENCES `fees` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `parking_batches` (
  `period_month` date NOT NULL,
  `cutoff_date` date NOT NULL,
  `fee_id` bigint DEFAULT NULL,
  PRIMARY KEY (`period_month`),
  UNIQUE KEY `fee_id` (`fee_id`),
  CONSTRAINT `parking_batches_ibfk_1` FOREIGN KEY (`fee_id`) REFERENCES `fees` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `parking_fee_adjustments` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `household_fee_id` bigint NOT NULL,
  `vehicle_id` bigint NOT NULL,
  `actor_id` bigint NOT NULL,
  `action` varchar(12) NOT NULL,
  `previous_amount` decimal(15,2) NOT NULL,
  `new_amount` decimal(15,2) NOT NULL,
  `adjusted_at` timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `household_fee_id` (`household_fee_id`,`vehicle_id`,`action`),
  KEY `vehicle_id` (`vehicle_id`),
  KEY `actor_id` (`actor_id`),
  CONSTRAINT `parking_fee_adjustments_ibfk_1` FOREIGN KEY (`household_fee_id`) REFERENCES `household_fees` (`id`),
  CONSTRAINT `parking_fee_adjustments_ibfk_2` FOREIGN KEY (`vehicle_id`) REFERENCES `parking_vehicles` (`id`),
  CONSTRAINT `parking_fee_adjustments_ibfk_3` FOREIGN KEY (`actor_id`) REFERENCES `users` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `parking_rates` (
  `vehicle_type` varchar(12) NOT NULL,
  `amount` decimal(15,2) NOT NULL,
  PRIMARY KEY (`vehicle_type`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `parking_registration_requests` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `household_id` bigint NOT NULL,
  `requested_by` bigint NOT NULL,
  `plate` varchar(20) NOT NULL,
  `vehicle_type` varchar(12) NOT NULL,
  `start_month` date NOT NULL,
  `household_code` varchar(32) NOT NULL,
  `apartment_number` varchar(32) DEFAULT NULL,
  `status` varchar(16) NOT NULL DEFAULT 'PENDING',
  `reason` varchar(500) DEFAULT NULL,
  `vehicle_id` bigint DEFAULT NULL,
  `reviewed_by` bigint DEFAULT NULL,
  `created_at` timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `reviewed_at` timestamp NULL DEFAULT NULL,
  `request_kind` varchar(12) NOT NULL DEFAULT 'REGISTER',
  PRIMARY KEY (`id`),
  KEY `ix_parking_request_vehicle` (`vehicle_id`,`status`,`request_kind`),
  CONSTRAINT `ck_parking_request_kind` CHECK (`request_kind` IN ('REGISTER','CANCEL')),
  CONSTRAINT `ck_parking_cancel_vehicle` CHECK (`request_kind`='REGISTER' OR `vehicle_id` IS NOT NULL),
  KEY `requested_by` (`requested_by`),
  KEY `reviewed_by` (`reviewed_by`),
  KEY `vehicle_id` (`vehicle_id`),
  KEY `ix_parking_request_household` (`household_id`,`status`),
  KEY `ix_parking_request_plate` (`plate`,`status`),
  CONSTRAINT `parking_registration_requests_ibfk_1` FOREIGN KEY (`household_id`) REFERENCES `households` (`id`),
  CONSTRAINT `parking_registration_requests_ibfk_2` FOREIGN KEY (`requested_by`) REFERENCES `users` (`id`),
  CONSTRAINT `parking_registration_requests_ibfk_3` FOREIGN KEY (`reviewed_by`) REFERENCES `users` (`id`),
  CONSTRAINT `parking_registration_requests_ibfk_4` FOREIGN KEY (`vehicle_id`) REFERENCES `parking_vehicles` (`id`),
  CONSTRAINT `ck_parking_request_status` CHECK ((`status` in (_utf8mb4'PENDING',_utf8mb4'APPROVED',_utf8mb4'REJECTED'))),
  CONSTRAINT `ck_parking_request_type` CHECK ((`vehicle_type` in (_utf8mb4'CAR',_utf8mb4'MOTORBIKE')))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `parking_snapshots` (
  `household_fee_id` bigint NOT NULL,
  `vehicle_type` varchar(12) NOT NULL,
  `vehicle_count` int NOT NULL,
  `unit_price` decimal(15,2) NOT NULL,
  PRIMARY KEY (`household_fee_id`,`vehicle_type`),
  CONSTRAINT `parking_snapshots_ibfk_1` FOREIGN KEY (`household_fee_id`) REFERENCES `household_fees` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `parking_vehicles` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `household_id` bigint NOT NULL,
  `plate` varchar(20) NOT NULL,
  `vehicle_type` varchar(12) NOT NULL,
  `starts_on` date NOT NULL,
  `ends_on` date DEFAULT NULL,
  `active_plate` varchar(20) DEFAULT NULL,
  `version` bigint NOT NULL DEFAULT '0',
  PRIMARY KEY (`id`),
  UNIQUE KEY `active_plate` (`active_plate`),
  KEY `household_id` (`household_id`),
  CONSTRAINT `parking_vehicles_ibfk_1` FOREIGN KEY (`household_id`) REFERENCES `households` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `payment_adjustments` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `payment_id` bigint NOT NULL,
  `action` varchar(12) NOT NULL,
  `reason` varchar(500) NOT NULL,
  `performed_by` bigint NOT NULL,
  `performed_at` datetime(6) NOT NULL,
  `before_amount` decimal(19,2) NOT NULL,
  `after_amount` decimal(19,2) NOT NULL,
  `before_status` varchar(12) NOT NULL,
  `after_status` varchar(12) NOT NULL,
  `before_state` json NOT NULL,
  `after_state` json NOT NULL,
  PRIMARY KEY (`id`),
  KEY `fk_payment_adjustments_actor` (`performed_by`),
  KEY `ix_payment_adjustments_payment` (`payment_id`,`performed_at`,`id`),
  CONSTRAINT `fk_payment_adjustments_actor` FOREIGN KEY (`performed_by`) REFERENCES `users` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT `fk_payment_adjustments_payment` FOREIGN KEY (`payment_id`) REFERENCES `payments` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT `ck_payment_adjustments_action` CHECK ((`action` in (_utf8mb4'ADJUST',_utf8mb4'CANCEL'))),
  CONSTRAINT `ck_payment_adjustments_reason` CHECK ((char_length(trim(`reason`)) > 0))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `payment_claims` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `household_fee_id` bigint DEFAULT NULL,
  `submitted_by` bigint NOT NULL,
  `amount` decimal(19,2) NOT NULL,
  `image_type` varchar(20) NOT NULL,
  `image_data` mediumblob NOT NULL,
  `status` varchar(12) NOT NULL DEFAULT 'PENDING',
  `submitted_at` datetime(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  `reviewed_by` bigint DEFAULT NULL,
  `reviewed_at` datetime(6) DEFAULT NULL,
  `review_note` varchar(500) DEFAULT NULL,
  `payment_id` bigint DEFAULT NULL,
  `voluntary_fee_id` bigint DEFAULT NULL,
  `voluntary_household_id` bigint DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `payment_id` (`payment_id`),
  KEY `fk_claim_submitter` (`submitted_by`),
  KEY `fk_claim_reviewer` (`reviewed_by`),
  KEY `ix_claim_fee_status` (`household_fee_id`,`status`),
  KEY `ix_claim_status_date` (`status`,`submitted_at`),
  KEY `fk_claim_voluntary_household` (`voluntary_household_id`),
  KEY `ix_claim_voluntary` (`voluntary_fee_id`,`voluntary_household_id`,`status`),
  CONSTRAINT `fk_claim_fee` FOREIGN KEY (`household_fee_id`) REFERENCES `household_fees` (`id`),
  CONSTRAINT `fk_claim_payment` FOREIGN KEY (`payment_id`) REFERENCES `payments` (`id`),
  CONSTRAINT `fk_claim_reviewer` FOREIGN KEY (`reviewed_by`) REFERENCES `users` (`id`),
  CONSTRAINT `fk_claim_submitter` FOREIGN KEY (`submitted_by`) REFERENCES `users` (`id`),
  CONSTRAINT `fk_claim_voluntary_fee` FOREIGN KEY (`voluntary_fee_id`) REFERENCES `fees` (`id`),
  CONSTRAINT `fk_claim_voluntary_household` FOREIGN KEY (`voluntary_household_id`) REFERENCES `households` (`id`),
  CONSTRAINT `ck_claim_amount` CHECK ((`amount` > 0)),
  CONSTRAINT `ck_claim_source` CHECK ((((`household_fee_id` is not null) and (`voluntary_fee_id` is null) and (`voluntary_household_id` is null)) or ((`household_fee_id` is null) and (`voluntary_fee_id` is not null) and (`voluntary_household_id` is not null)))),
  CONSTRAINT `ck_claim_status` CHECK ((`status` in (_utf8mb4'PENDING',_utf8mb4'APPROVED',_utf8mb4'REJECTED')))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `payments` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `household_fee_id` bigint DEFAULT NULL,
  `amount` decimal(19,2) NOT NULL,
  `original_amount` decimal(19,2) NOT NULL,
  `recorded_at` datetime(6) NOT NULL,
  `recorded_by` bigint NOT NULL,
  `idempotency_key` char(36) NOT NULL,
  `request_hash` char(64) NOT NULL,
  `status` varchar(12) NOT NULL DEFAULT 'ACTIVE',
  `adjusted_at` datetime(6) DEFAULT NULL,
  `adjusted_by` bigint DEFAULT NULL,
  `voluntary_fee_id` bigint DEFAULT NULL,
  `voluntary_household_id` bigint DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_payments_actor_idempotency` (`recorded_by`,`idempotency_key`),
  KEY `ix_payments_household_fee_recorded` (`household_fee_id`,`recorded_at`,`id`),
  KEY `fk_payments_adjusted_by` (`adjusted_by`),
  KEY `fk_payments_voluntary_household` (`voluntary_household_id`),
  KEY `ix_payments_voluntary_fee` (`voluntary_fee_id`,`voluntary_household_id`,`recorded_at`),
  CONSTRAINT `fk_payments_actor` FOREIGN KEY (`recorded_by`) REFERENCES `users` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT `fk_payments_adjusted_by` FOREIGN KEY (`adjusted_by`) REFERENCES `users` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT `fk_payments_household_fee` FOREIGN KEY (`household_fee_id`) REFERENCES `household_fees` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT `fk_payments_voluntary_fee` FOREIGN KEY (`voluntary_fee_id`) REFERENCES `fees` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT `fk_payments_voluntary_household` FOREIGN KEY (`voluntary_household_id`) REFERENCES `households` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT `ck_payments_amount_positive` CHECK (((`status` = _utf8mb4'CANCELLED') or (`amount` > 0))),
  CONSTRAINT `ck_payments_original_amount_positive` CHECK ((`original_amount` > 0)),
  CONSTRAINT `ck_payments_source` CHECK ((((`household_fee_id` is not null) and (`voluntary_fee_id` is null) and (`voluntary_household_id` is null)) or ((`household_fee_id` is null) and (`voluntary_fee_id` is not null) and (`voluntary_household_id` is not null)))),
  CONSTRAINT `ck_payments_status` CHECK ((`status` in (_utf8mb4'ACTIVE',_utf8mb4'ADJUSTED',_utf8mb4'CANCELLED')))
) ENGINE=InnoDB AUTO_INCREMENT=4 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `temporary_guests` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `identity_number` varchar(12) NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_temporary_guest_identity` (`identity_number`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
CREATE TABLE `residence_records` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `resident_id` bigint DEFAULT NULL,
  `household_id` bigint NOT NULL,
  `type` varchar(24) NOT NULL,
  `start_date` date NOT NULL,
  `end_date` date DEFAULT NULL,
  `cancelled_at` datetime(6) DEFAULT NULL,
  `cancel_reason` varchar(500) DEFAULT NULL,
  `note` varchar(500) DEFAULT NULL,
  `version` bigint NOT NULL DEFAULT '0',
  `created_at` datetime(6) NOT NULL,
  `updated_at` datetime(6) NOT NULL,
  `guest_id` bigint DEFAULT NULL,
  `guest_name` varchar(120) DEFAULT NULL,
  `guest_birth_date` date DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `ix_residence_guest_dates` (`guest_id`,`start_date`,`end_date`),
  CONSTRAINT `fk_residence_guest` FOREIGN KEY (`guest_id`) REFERENCES `temporary_guests` (`id`) ON DELETE RESTRICT,
  CONSTRAINT `ck_residence_subject` CHECK (
    (`resident_id` IS NOT NULL AND `guest_id` IS NULL AND `guest_name` IS NULL AND `guest_birth_date` IS NULL)
    OR (`resident_id` IS NULL AND `guest_id` IS NOT NULL AND `guest_name` IS NOT NULL AND `guest_birth_date` IS NOT NULL AND `type`='TEMPORARY_STAY' AND `end_date` IS NOT NULL)
  ),
  KEY `ix_residence_resident_dates` (`resident_id`,`start_date`,`end_date`),
  KEY `ix_residence_household_type_date` (`household_id`,`type`,`start_date`),
  CONSTRAINT `fk_residence_household` FOREIGN KEY (`household_id`) REFERENCES `households` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT `fk_residence_resident` FOREIGN KEY (`resident_id`) REFERENCES `residents` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT `ck_residence_cancel` CHECK ((((`cancelled_at` is null) and (`cancel_reason` is null)) or ((`cancelled_at` is not null) and (`cancel_reason` is not null) and (char_length(trim(`cancel_reason`)) > 0)))),
  CONSTRAINT `ck_residence_dates` CHECK (((`end_date` is null) or (`end_date` >= `start_date`))),
  CONSTRAINT `ck_residence_type` CHECK ((`type` in (_utf8mb4'TEMPORARY_STAY',_utf8mb4'TEMPORARY_ABSENCE')))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `resident_account_households` (
  `user_id` bigint NOT NULL,
  `household_id` bigint NOT NULL,
  PRIMARY KEY (`user_id`),
  UNIQUE KEY `household_id` (`household_id`),
  CONSTRAINT `fk_resident_account_household` FOREIGN KEY (`household_id`) REFERENCES `households` (`id`),
  CONSTRAINT `fk_resident_account_user` FOREIGN KEY (`user_id`) REFERENCES `users` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `resident_changes` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `resident_id` bigint NOT NULL,
  `change_type` varchar(24) NOT NULL,
  `effective_on` date NOT NULL,
  `from_household_id` bigint DEFAULT NULL,
  `to_household_id` bigint DEFAULT NULL,
  `recorded_by` bigint NOT NULL,
  `recorded_at` datetime(6) NOT NULL,
  `reason` varchar(500) NOT NULL,
  `before_state` json DEFAULT NULL,
  `after_state` json NOT NULL,
  `operation_id` char(36) NOT NULL,
  `command_key` char(36) DEFAULT NULL,
  `request_hash` char(64) NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_changes_operation_resident_type` (`operation_id`,`resident_id`,`change_type`),
  UNIQUE KEY `uk_changes_command_key` (`command_key`),
  KEY `ix_changes_resident_effective` (`resident_id`,`effective_on`,`id`),
  KEY `ix_changes_from_effective` (`from_household_id`,`effective_on`),
  KEY `ix_changes_to_effective` (`to_household_id`,`effective_on`),
  KEY `ix_changes_actor` (`recorded_by`),
  CONSTRAINT `fk_changes_actor` FOREIGN KEY (`recorded_by`) REFERENCES `users` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT `fk_changes_from_household` FOREIGN KEY (`from_household_id`) REFERENCES `households` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT `fk_changes_resident` FOREIGN KEY (`resident_id`) REFERENCES `residents` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT `fk_changes_to_household` FOREIGN KEY (`to_household_id`) REFERENCES `households` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT `ck_changes_reason` CHECK ((char_length(trim(`reason`)) > 0)),
  CONSTRAINT `ck_changes_type` CHECK ((`change_type` in (_utf8mb4'ADD',_utf8mb4'MOVE_IN',_utf8mb4'MOVE_OUT',_utf8mb4'TRANSFER',_utf8mb4'HEAD_CHANGE',_utf8mb4'SPLIT')))
) ENGINE=InnoDB AUTO_INCREMENT=2 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `residents` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `household_id` bigint NOT NULL,
  `full_name` varchar(120) NOT NULL,
  `date_of_birth` date NOT NULL,
  `gender` varchar(16) NOT NULL,
  `identity_number` varchar(12) DEFAULT NULL,
  `relationship` varchar(24) NOT NULL,
  `status` varchar(16) NOT NULL,
  `version` bigint NOT NULL DEFAULT '0',
  `created_at` datetime(6) NOT NULL,
  `updated_at` datetime(6) NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_residents_id_household` (`id`,`household_id`),
  UNIQUE KEY `uk_residents_identity_number` (`identity_number`),
  KEY `ix_residents_household_status_id` (`household_id`,`status`,`id`),
  KEY `ix_residents_full_name_id` (`full_name`,`id`),
  CONSTRAINT `fk_residents_household` FOREIGN KEY (`household_id`) REFERENCES `households` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT `ck_residents_gender` CHECK ((`gender` in (_utf8mb4'MALE',_utf8mb4'FEMALE',_utf8mb4'OTHER',_utf8mb4'UNSPECIFIED'))),
  CONSTRAINT `ck_residents_relationship` CHECK ((`relationship` in (_utf8mb4'HEAD',_utf8mb4'SPOUSE',_utf8mb4'CHILD',_utf8mb4'PARENT',_utf8mb4'SIBLING',_utf8mb4'GRANDPARENT',_utf8mb4'GRANDCHILD',_utf8mb4'OTHER'))),
  CONSTRAINT `ck_residents_status` CHECK ((`status` in (_utf8mb4'ACTIVE',_utf8mb4'INACTIVE')))
) ENGINE=InnoDB AUTO_INCREMENT=6 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `roles` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `name` varchar(50) NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_roles_name` (`name`)
) ENGINE=InnoDB AUTO_INCREMENT=5 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `user_roles` (
  `user_id` bigint NOT NULL,
  `role_id` bigint NOT NULL,
  PRIMARY KEY (`user_id`,`role_id`),
  KEY `fk_user_roles_role` (`role_id`),
  CONSTRAINT `fk_user_roles_role` FOREIGN KEY (`role_id`) REFERENCES `roles` (`id`),
  CONSTRAINT `fk_user_roles_user` FOREIGN KEY (`user_id`) REFERENCES `users` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `users` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `username` varchar(50) NOT NULL,
  `full_name` varchar(100) NOT NULL,
  `password_hash` varchar(100) NOT NULL,
  `status` varchar(20) NOT NULL,
  `created_at` timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `auth_version` bigint NOT NULL DEFAULT '0',
  `phone_number` varchar(15) DEFAULT NULL,
  `login_attempt_count` smallint NOT NULL DEFAULT '0',
  `login_window_generation` bigint NOT NULL DEFAULT '0',
  `login_window_expires_at` datetime(6) DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_users_username` (`username`),
  UNIQUE KEY `uk_users_phone_number` (`phone_number`),
  CONSTRAINT `ck_users_status` CHECK ((`status` in (_utf8mb4'PENDING',_utf8mb4'ACTIVE',_utf8mb4'LOCKED')))
) ENGINE=InnoDB AUTO_INCREMENT=3 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `utility_adjustments` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `invoice_id` bigint NOT NULL,
  `household_id` bigint NOT NULL,
  `old_amount` decimal(19,2) NOT NULL,
  `new_amount` decimal(19,2) NOT NULL,
  `reason` varchar(500) NOT NULL,
  `actor_id` bigint NOT NULL,
  `recorded_at` timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `invoice_id` (`invoice_id`),
  KEY `household_id` (`household_id`),
  KEY `actor_id` (`actor_id`),
  CONSTRAINT `utility_adjustments_ibfk_1` FOREIGN KEY (`invoice_id`) REFERENCES `utility_invoices` (`id`),
  CONSTRAINT `utility_adjustments_ibfk_2` FOREIGN KEY (`household_id`) REFERENCES `households` (`id`),
  CONSTRAINT `utility_adjustments_ibfk_3` FOREIGN KEY (`actor_id`) REFERENCES `users` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `utility_invoices` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `service_type` varchar(12) NOT NULL,
  `period_month` date NOT NULL,
  `reference_code` varchar(100) NOT NULL,
  `issued_on` date NOT NULL,
  `due_on` date NOT NULL,
  `total_amount` decimal(19,2) NOT NULL,
  `note` varchar(500) DEFAULT NULL,
  `fee_id` bigint DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `service_type` (`service_type`,`period_month`),
  UNIQUE KEY `fee_id` (`fee_id`),
  CONSTRAINT `utility_invoices_ibfk_1` FOREIGN KEY (`fee_id`) REFERENCES `fees` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `utility_lines` (
  `invoice_id` bigint NOT NULL,
  `household_id` bigint NOT NULL,
  `amount` decimal(19,2) NOT NULL,
  PRIMARY KEY (`invoice_id`,`household_id`),
  KEY `household_id` (`household_id`),
  CONSTRAINT `utility_lines_ibfk_1` FOREIGN KEY (`invoice_id`) REFERENCES `utility_invoices` (`id`),
  CONSTRAINT `utility_lines_ibfk_2` FOREIGN KEY (`household_id`) REFERENCES `households` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40103 SET TIME_ZONE=@OLD_TIME_ZONE */;

/*!40101 SET SQL_MODE=@OLD_SQL_MODE */;
/*!40014 SET FOREIGN_KEY_CHECKS=@OLD_FOREIGN_KEY_CHECKS */;
/*!40014 SET UNIQUE_CHECKS=@OLD_UNIQUE_CHECKS */;
/*!40101 SET CHARACTER_SET_CLIENT=@OLD_CHARACTER_SET_CLIENT */;
/*!40101 SET CHARACTER_SET_RESULTS=@OLD_CHARACTER_SET_RESULTS */;
/*!40101 SET COLLATION_CONNECTION=@OLD_COLLATION_CONNECTION */;
/*!40111 SET SQL_NOTES=@OLD_SQL_NOTES */;

