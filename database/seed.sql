-- MySQL dump 10.13  Distrib 8.0.46, for Win64 (x86_64)
--
-- Host: localhost    Database: KISII_LIBRARY_API
-- ------------------------------------------------------
-- Server version	8.0.46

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

--
-- Dumping data for table `authors`
--

LOCK TABLES `authors` WRITE;
/*!40000 ALTER TABLE `authors` DISABLE KEYS */;
INSERT INTO `authors` (`author_id`, `name`, `bio`) VALUES (1,'Chinua Achebe','Nigerian novelist'),(2,'Ngugi wa Thiong\'o','Kenyan writer and academic'),(3,'Thomas H. Cormen','Computer science author'),(4,'Alan Beaulieu','Database author');
/*!40000 ALTER TABLE `authors` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Dumping data for table `book_authors`
--

LOCK TABLES `book_authors` WRITE;
/*!40000 ALTER TABLE `book_authors` DISABLE KEYS */;
INSERT INTO `book_authors` (`book_id`, `author_id`) VALUES (1,1),(2,2),(3,3),(4,4);
/*!40000 ALTER TABLE `book_authors` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Dumping data for table `book_predictions`
--

LOCK TABLES `book_predictions` WRITE;
/*!40000 ALTER TABLE `book_predictions` DISABLE KEYS */;
INSERT INTO `book_predictions` (`forecast_id`, `book_id`, `forecast_period`, `estimated_loans`, `confidence`) VALUES (1,1,'2027-01-01',12.00,0.8500),(2,1,'2027-02-01',15.00,0.8200),(3,2,'2027-01-01',10.00,0.9000),(4,2,'2027-02-01',13.00,0.8700),(5,3,'2027-01-01',20.00,0.9100),(6,3,'2027-02-01',24.00,0.8800),(7,4,'2027-01-01',8.00,0.8000),(8,4,'2027-02-01',11.00,0.8300);
/*!40000 ALTER TABLE `book_predictions` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Dumping data for table `books`
--

LOCK TABLES `books` WRITE;
/*!40000 ALTER TABLE `books` DISABLE KEYS */;
INSERT INTO `books` (`book_id`, `isbn`, `title`, `description`, `publisher`, `published_year`, `category_id`, `total_copies`, `available_copies`) VALUES (1,'9780000000001','Things Fall Apart','A novel about Okonkwo and his village','Heinemann',1958,1,3,3),(2,'9780000000002','The River Between','A novel set in colonial Kenya','Heinemann',1965,1,2,1),(3,'9780000000003','Introduction to Algorithms','A standard algorithms textbook','MIT Press',2009,2,2,0),(4,'9780000000004','Learning SQL','A beginner guide to SQL','O\'Reilly Media',2020,2,1,1);
/*!40000 ALTER TABLE `books` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Dumping data for table `categories`
--

LOCK TABLES `categories` WRITE;
/*!40000 ALTER TABLE `categories` DISABLE KEYS */;
INSERT INTO `categories` (`category_id`, `name`, `description`) VALUES (1,'Fiction','Novels and short stories'),(2,'Computer Science','Programming, algorithms and databases'),(3,'History','History and African studies');
/*!40000 ALTER TABLE `categories` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Dumping data for table `fines`
--

LOCK TABLES `fines` WRITE;
/*!40000 ALTER TABLE `fines` DISABLE KEYS */;
INSERT INTO `fines` (`fine_id`, `loan_id`, `member_id`, `amount`, `reason`, `status`, `issued_at`, `paid_at`, `mpesa_receipt`) VALUES (1,2,2,100.00,'overdue','unpaid','2026-11-28 10:00:00',NULL,NULL),(2,1,1,200.00,'damage','paid','2026-11-28 15:00:00','2026-12-02 12:00:00','TESTMPESA001');
/*!40000 ALTER TABLE `fines` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Dumping data for table `loans`
--

LOCK TABLES `loans` WRITE;
/*!40000 ALTER TABLE `loans` DISABLE KEYS */;
INSERT INTO `loans` (`loan_id`, `book_id`, `member_id`, `borrowed_at`, `due_date`, `returned_at`, `renewal_count`, `status`) VALUES (1,1,1,'2026-11-15 09:00:00','2026-11-29 17:00:00','2026-11-28 14:00:00',0,'returned'),(2,3,2,'2026-11-10 10:00:00','2026-11-24 17:00:00',NULL,1,'overdue'),(3,2,1,'2026-12-01 09:30:00','2026-12-15 17:00:00',NULL,0,'active'),(4,3,3,'2026-12-05 11:00:00','2026-12-19 17:00:00',NULL,0,'active');
/*!40000 ALTER TABLE `loans` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Dumping data for table `members`
--

LOCK TABLES `members` WRITE;
/*!40000 ALTER TABLE `members` DISABLE KEYS */;
INSERT INTO `members` (`member_id`, `reg_no`, `full_name`, `email`, `phone`, `member_type`, `password_hash`, `role`, `is_active`, `created_at`) VALUES (1,'CS/0001/2022','Ethan Carter','ethan.carter@library.test','0700000001','student','12ae83df50597e11ac16dc545fec366665f090b4ccdb7ad733d5e864f65463be','member',1,'2026-12-12 23:32:19'),(2,'CS/0002/2022','Olivia Bennett','olivia.bennett@library.test','0700000002','student','12ae83df50597e11ac16dc545fec366665f090b4ccdb7ad733d5e864f65463be','member',1,'2026-12-12 23:32:19'),(3,'CS/0003/2022','Noah Williams','noah.williams@library.test','0700000003','student','12ae83df50597e11ac16dc545fec366665f090b4ccdb7ad733d5e864f65463be','member',1,'2026-12-12 23:32:19'),(4,'STAFF/001','Daniel Brooks','daniel.brooks@library.test','0700000004','staff','12ae83df50597e11ac16dc545fec366665f090b4ccdb7ad733d5e864f65463be','librarian',1,'2026-12-12 23:32:19');
/*!40000 ALTER TABLE `members` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Dumping data for table `notifications`
--

LOCK TABLES `notifications` WRITE;
/*!40000 ALTER TABLE `notifications` DISABLE KEYS */;
INSERT INTO `notifications` (`notification_id`, `member_id`, `channel`, `subject`, `message`, `status`, `sent_at`) VALUES (1,2,'email','Overdue Book Reminder','Your loan of Introduction to Algorithms is overdue. Please return it or contact the library.','sent','2026-11-25 09:00:00'),(2,1,'sms','Book Return Reminder','Your loan of The River Between is due on 15 December 2026.','sent','2026-12-12 08:00:00'),(3,3,'email','Loan Confirmation','Your loan of Introduction to Algorithms has been recorded. The due date is 19 December 2026.','sent','2026-12-05 11:30:00'),(4,1,'email','Reservation Confirmation','Your reservation for Introduction to Algorithms has been received. You are in the waiting queue.','pending',NULL);
/*!40000 ALTER TABLE `notifications` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Dumping data for table `payments`
--

LOCK TABLES `payments` WRITE;
/*!40000 ALTER TABLE `payments` DISABLE KEYS */;
INSERT INTO `payments` (`payment_id`, `fine_id`, `phone`, `amount`, `payment_method`, `checkout_request_id`, `mpesa_receipt`, `status`, `paid_at`, `created_at`) VALUES (1,2,'0700000001',200.00,'M-Pesa','TEST-CHECKOUT-001','TESTMPESA001','successful','2026-12-02 12:00:00','2026-12-12 23:32:19'),(2,1,'0700000002',100.00,'M-Pesa','TEST-CHECKOUT-002',NULL,'pending',NULL,'2026-12-12 23:32:19');
/*!40000 ALTER TABLE `payments` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Dumping data for table `reservations`
--

LOCK TABLES `reservations` WRITE;
/*!40000 ALTER TABLE `reservations` DISABLE KEYS */;
INSERT INTO `reservations` (`reservation_id`, `book_id`, `member_id`, `reserved_at`, `expires_at`, `status`) VALUES (1,3,1,'2026-12-10 10:00:00','2026-12-24 17:00:00','waiting'),(2,2,2,'2026-12-11 09:00:00','2026-12-25 17:00:00','waiting');
/*!40000 ALTER TABLE `reservations` ENABLE KEYS */;
UNLOCK TABLES;
/*!40103 SET TIME_ZONE=@OLD_TIME_ZONE */;

/*!40101 SET SQL_MODE=@OLD_SQL_MODE */;
/*!40014 SET FOREIGN_KEY_CHECKS=@OLD_FOREIGN_KEY_CHECKS */;
/*!40014 SET UNIQUE_CHECKS=@OLD_UNIQUE_CHECKS */;
/*!40101 SET CHARACTER_SET_CLIENT=@OLD_CHARACTER_SET_CLIENT */;
/*!40101 SET CHARACTER_SET_RESULTS=@OLD_CHARACTER_SET_RESULTS */;
/*!40101 SET COLLATION_CONNECTION=@OLD_COLLATION_CONNECTION */;
/*!40111 SET SQL_NOTES=@OLD_SQL_NOTES */;

-- Dump completed on 2026-12-13  3:02:43
