# DANH SÁCH ENTITY, ENUM, REPOSITORY VÀ QUAN HỆ THỰC TẾ TRONG MÃ NGUỒN

> Toàn bộ 55 `@Entity`, 37 `Enum` và 54 `Repository` được trích xuất trực tiếp từ `com.buildingcare.entity`, `com.buildingcare.entity.enums` và `com.buildingcare.repository`.
> Các trường khóa ngoại dạng **plain `Long` ID** (không khai báo `@ManyToOne` / `@OneToOne`) được tách riêng khỏi **quan hệ JPA thực tế** để không suy diễn sai trong Class Diagram.

---

## 1. Tổng hợp 55 `@Entity` và Quan hệ JPA thực tế

| # | Entity | Bảng (`@Table`) | Quan hệ JPA (`@ManyToOne` / `@OneToMany` / `@OneToOne`) | Plain `Long` ID (không có JPA relation) | Enum sử dụng |
|---|---|---|---|---|---|
| 1 | `User` | `users` | `userRoles`: `@OneToMany(mappedBy="user", cascade=ALL, orphanRemoval=true)` -> `UserRole` | — | `UserStatus` |
| 2 | `Role` | `roles` | — | — | `RoleCode` |
| 3 | `UserRole` | `user_roles` | `user`: `@ManyToOne(LAZY)` -> `User`; `role`: `@ManyToOne(EAGER)` -> `Role` | — | — |
| 4 | `RefreshToken` | `refresh_tokens` | `user`: `@ManyToOne(LAZY)` -> `User` | — | — |
| 5 | `PasswordResetToken` | `password_reset_tokens` | `user`: `@ManyToOne(LAZY)` -> `User` | — | — |
| 6 | `ActivityLog` | `activity_logs` | `user`: `@ManyToOne(LAZY)` -> `User` | `entityId` | — |
| 7 | `SystemSetting` | `system_settings` | `updatedBy`: `@ManyToOne(LAZY)` -> `User` | — | — |
| 8 | `Building` | `buildings` | — | — | — |
| 9 | `Floor` | `floors` | `building`: `@ManyToOne(LAZY)` -> `Building` | — | — |
| 10 | `Apartment` | `apartments` | `building`: `@ManyToOne(LAZY)` -> `Building`; `floor`: `@ManyToOne(LAZY)` -> `Floor` | — | `ApartmentStatus` |
| 11 | `Resident` | `residents` | `user`: `@OneToOne(LAZY)` -> `User` | — | — |
| 12 | `ApartmentOwner` | `apartment_owners` | `apartment`: `@ManyToOne(LAZY)` -> `Apartment`; `resident`: `@ManyToOne(LAZY)` -> `Resident`; `approvedBy`: `@ManyToOne(LAZY)` -> `User` | `sourceRequestId` | `OwnershipType` |
| 13 | `ApartmentResident` | `apartment_residents` | `apartment`: `@ManyToOne(LAZY)` -> `Apartment`; `resident`: `@ManyToOne(LAZY)` -> `Resident`; `approvedBy`: `@ManyToOne(LAZY)` -> `User` | `sourceRequestId` | `RelationshipType`, `ResidencyStatus` |
| 14 | `ResidencyRequest` | `residency_requests` | `resident`: `@ManyToOne(LAZY)` -> `Resident`; `apartment`: `@ManyToOne(LAZY)` -> `Apartment`; `createdBy`: `@ManyToOne(LAZY)` -> `User`; `reviewedBy`: `@ManyToOne(LAZY)` -> `User` | — | `ResidencyRequestType`, `RelationshipType`, `ResidencyRequestStatus`, `RegistrationChannel`, `OwnershipType` |
| 15 | `ResidencyDocument` | `residency_documents` | `request`: `@ManyToOne(LAZY)` -> `ResidencyRequest`; `uploadedBy`: `@ManyToOne(LAZY)` -> `User`; `verifiedBy`: `@ManyToOne(LAZY)` -> `User` | — | `DocumentType`, `DocumentVerificationStatus` |
| 16 | `ResidentInvitation` | `resident_invitations` | `apartment`: `@ManyToOne(LAZY)` -> `Apartment`; `invitedByUser`: `@ManyToOne(LAZY)` -> `User`; `inviteeResident`: `@ManyToOne(LAZY)` -> `Resident` | `residencyRequestId` | `RelationshipType`, `InvitationStatus` |
| 17 | `ResidencyRelationshipLog` | `residency_relationship_logs` | `apartment`: `@ManyToOne(LAZY)` -> `Apartment`; `resident`: `@ManyToOne(LAZY)` -> `Resident`; `actorUser`: `@ManyToOne(LAZY)` -> `User` | `requestId` | — |
| 18 | `ApartmentContract` | `apartment_contracts` | `apartment`: `@ManyToOne(LAZY)` -> `Apartment`; `signerResident`: `@ManyToOne(LAZY)` -> `Resident`; `residencyRequest`: `@ManyToOne(LAZY)` -> `ResidencyRequest`; `createdBy`: `@ManyToOne(LAZY)` -> `User`; `verifiedBy`: `@ManyToOne(LAZY)` -> `User`; `terminatedBy`: `@ManyToOne(LAZY)` -> `User` | `linkedOwnerId`, `linkedResidencyId` | `ContractType`, `ContractSignerRole`, `ContractStatus` |
| 19 | `ContractHistory` | `contract_histories` | `contract`: `@ManyToOne(LAZY)` -> `ApartmentContract`; `actor`: `@ManyToOne(LAZY)` -> `User` | — | — |
| 20 | `Vehicle` | `vehicles` | `apartment`: `@ManyToOne(LAZY)` -> `Apartment`; `resident`: `@ManyToOne(LAZY)` -> `Resident` | — | `VehicleType`, `VehicleStatus` |
| 21 | `FeeType` | `fee_types` | — | — | `CalculationMethod`, `FeeCategory` |
| 22 | `Invoice` | `invoices` | `apartment`: `@ManyToOne(LAZY)` -> `Apartment`; `createdBy`: `@ManyToOne(LAZY)` -> `User`; `items`: `@OneToMany(mappedBy="invoice", cascade=ALL, orphanRemoval=true)` -> `InvoiceItem` | — | `InvoiceStatus` |
| 23 | `InvoiceItem` | `invoice_items` | `invoice`: `@ManyToOne(LAZY)` -> `Invoice`; `feeType`: `@ManyToOne(LAZY)` -> `FeeType` | — | `CalculationMethod` |
| 24 | `Payment` | `payments` | `invoice`: `@ManyToOne(LAZY)` -> `Invoice`; `apartment`: `@ManyToOne(LAZY)` -> `Apartment`; `recordedBy`: `@ManyToOne(LAZY)` -> `User`; `confirmedBy`: `@ManyToOne(LAZY)` -> `User` | — | `PaymentMethod`, `PaymentStatus` |
| 25 | `PaymentAccount` | `payment_accounts` | — | — | — |
| 26 | `UtilityBillingPeriod` | `utility_billing_periods` | `assignedUser`: `@ManyToOne(LAZY)` -> `User`; `createdBy`: `@ManyToOne(LAZY)` -> `User` | — | `UtilityType`, `UtilityPeriodStatus` |
| 27 | `UtilityMeterReading` | `utility_meter_readings` | `apartment`: `@ManyToOne(LAZY)` -> `Apartment`; `period`: `@ManyToOne(LAZY)` -> `UtilityBillingPeriod`; `recordedBy`: `@ManyToOne(LAZY)` -> `User`; `confirmedBy`: `@ManyToOne(LAZY)` -> `User`; `assignedTechnician`: `@ManyToOne(LAZY)` -> `User` | `tariffId`, `billedInvoiceId` | `UtilityType`, `UtilityReadingStatus` |
| 28 | `UtilityTariff` | `utility_tariffs` | `createdBy`: `@ManyToOne(LAZY)` -> `User`; `updatedBy`: `@ManyToOne(LAZY)` -> `User`; `tiers`: `@OneToMany(mappedBy="tariff", cascade=ALL, orphanRemoval=true)` -> `UtilityTariffTier` | — | `UtilityType`, `TariffPricingMethod` |
| 29 | `UtilityTariffTier` | `utility_tariff_tiers` | `tariff`: `@ManyToOne(LAZY)` -> `UtilityTariff` | — | — |
| 30 | `UtilityTariffHistory` | `utility_tariff_histories` | `changedBy`: `@ManyToOne(LAZY)` -> `User` | `tariffId` | — |
| 31 | `ComplaintCategory` | `complaint_categories` | — | — | — |
| 32 | `Complaint` | `complaints` | `apartment`: `@ManyToOne(LAZY)` -> `Apartment`; `resident`: `@ManyToOne(LAZY)` -> `Resident`; `category`: `@ManyToOne(LAZY)` -> `ComplaintCategory` | — | `ComplaintPriority`, `ComplaintStatus` |
| 33 | `ComplaintAssignment` | `complaint_assignments` | `complaint`: `@ManyToOne(LAZY)` -> `Complaint`; `technician`: `@ManyToOne(LAZY)` -> `User`; `assignedBy`: `@ManyToOne(LAZY)` -> `User` | — | `AssignmentStatus` |
| 34 | `ComplaintAttachment` | `complaint_attachments` | `complaint`: `@ManyToOne(LAZY)` -> `Complaint`; `uploadedBy`: `@ManyToOne(LAZY)` -> `User` | — | `AttachmentStage` |
| 35 | `ComplaintComment` | `complaint_comments` | `complaint`: `@ManyToOne(LAZY)` -> `Complaint`; `user`: `@ManyToOne(LAZY)` -> `User` | — | — |
| 36 | `ComplaintRating` | `complaint_ratings` | `complaint`: `@OneToOne(LAZY)` -> `Complaint`; `resident`: `@ManyToOne(LAZY)` -> `Resident` | — | — |
| 37 | `ComplaintStatusHistory` | `complaint_status_history` | `complaint`: `@ManyToOne(LAZY)` -> `Complaint`; `changedBy`: `@ManyToOne(LAZY)` -> `User` | — | `ComplaintStatus` |
| 38 | `BuildingAsset` | `building_assets` | `building`: `@ManyToOne(LAZY)` -> `Building` | — | — |
| 39 | `MaintenanceSchedule` | `maintenance_schedules` | `asset`: `@ManyToOne(LAZY)` -> `BuildingAsset`; `assignedTechnician`: `@ManyToOne(LAZY)` -> `User` | — | — |
| 40 | `MaintenanceLog` | `maintenance_logs` | `asset`: `@ManyToOne(LAZY)` -> `BuildingAsset`; `schedule`: `@ManyToOne(LAZY)` -> `MaintenanceSchedule`; `performedBy`: `@ManyToOne(LAZY)` -> `User` | — | — |
| 41 | `Announcement` | `announcements` | `targetApartment`: `@ManyToOne(LAZY)` -> `Apartment`; `createdBy`: `@ManyToOne(LAZY)` -> `User` | — | `AnnouncementTargetType`, `AnnouncementType` |
| 42 | `Notification` | `notifications` | `user`: `@ManyToOne(LAZY)` -> `User` | `referenceId` | `NotificationType` |
| 43 | `BuildingDocument` | `building_documents` | `uploadedBy`: `@ManyToOne(LAZY)` -> `User` | — | — |
| 44 | `ChatRoom` | `chat_rooms` | — | `buildingId`, `createdByUserId`, `lastMessageId` | `ChatRoomType` |
| 45 | `ChatMember` | `chat_members` | `room`: `@ManyToOne(LAZY)` -> `ChatRoom` (`CASCADE`); `user`: `@ManyToOne(LAZY)` -> `User` (`CASCADE`) | `restrictedByUserId`, `lastReadMessageId` | `ChatMemberRole` |
| 46 | `ChatMessage` | `chat_messages` | `room`: `@ManyToOne(LAZY)` -> `ChatRoom` (`CASCADE`); `sender`: `@ManyToOne(LAZY)` -> `User`; `replyToMessage`: `@ManyToOne(LAZY)` -> `ChatMessage` | `recalledByUserId`, `deletedByUserId` | `ChatMessageType` |
| 47 | `ChatMessageAttachment` | `chat_message_attachments` | `message`: `@ManyToOne(LAZY)` -> `ChatMessage` (`CASCADE`) | `roomId`, `uploaderUserId` | `ChatAttachmentKind` |
| 48 | `ChatMessageRead` | `chat_message_reads` | `message`: `@ManyToOne(LAZY)` -> `ChatMessage` (`CASCADE`); `user`: `@ManyToOne(LAZY)` -> `User` (`CASCADE`) | `roomId` | — |
| 49 | `ChatPinnedMessage` | `chat_pinned_messages` | `room`: `@ManyToOne(LAZY)` -> `ChatRoom` (`CASCADE`); `message`: `@ManyToOne(LAZY)` -> `ChatMessage` (`CASCADE`); `pinnedBy`: `@ManyToOne(LAZY)` -> `User` | — | — |
| 50 | `ChatUserBlock` | `chat_user_blocks` | `blockerUser`: `@ManyToOne(LAZY)` -> `User` (`CASCADE`); `blockedUser`: `@ManyToOne(LAZY)` -> `User` (`CASCADE`) | — | — |
| 51 | `GoogleSheetsConfig` | `google_sheets_config` | `updatedBy`: `@ManyToOne(LAZY)` -> `User` | — | — |
| 52 | `GoogleSheetsConflict` | `google_sheets_conflicts` | `resolvedBy`: `@ManyToOne(LAZY)` -> `User` | `entityId` | — |
| 53 | `GoogleSheetsEntityMapping` | `google_sheets_entity_mappings` | — | `entityId` | — |
| 54 | `GoogleSheetsSyncLog` | `google_sheets_sync_logs` | — | `actorUserId` | — |
| 55 | `GoogleSheetsSyncQueue` | `google_sheets_sync_queue` | — | `entityId` | — |

---

## 2. Phân nhóm Class Diagram (CD-01 đến CD-08)

- **CD_01_User_Management**: `User`, `Role`, `UserRole`, `RefreshToken`, `PasswordResetToken`, `ActivityLog`, `SystemSetting` (+ Enums: `RoleCode`, `UserStatus`).
- **CD_02_Building_Apartment**: `Building`, `Floor`, `Apartment`, `Vehicle` (+ `Resident` tham chiếu; Enums: `ApartmentStatus`, `VehicleType`, `VehicleStatus`).
- **CD_03_Residency_Contract**: `Resident`, `ApartmentOwner`, `ApartmentResident`, `ResidencyRequest`, `ResidencyDocument`, `ResidentInvitation`, `ResidencyRelationshipLog`, `ApartmentContract`, `ContractHistory` (+ Enums: `OwnershipType`, `RelationshipType`, `ResidencyStatus`, `ResidencyRequestType`, `ResidencyRequestStatus`, `RegistrationChannel`, `DocumentType`, `DocumentVerificationStatus`, `InvitationStatus`, `ContractType`, `ContractSignerRole`, `ContractStatus`).
- **CD_04_Finance_Utility**: `FeeType`, `Invoice`, `InvoiceItem`, `Payment`, `PaymentAccount`, `UtilityBillingPeriod`, `UtilityMeterReading`, `UtilityTariff`, `UtilityTariffTier`, `UtilityTariffHistory` (+ Enums: `CalculationMethod`, `FeeCategory`, `InvoiceStatus`, `PaymentMethod`, `PaymentStatus`, `UtilityType`, `UtilityPeriodStatus`, `UtilityReadingStatus`, `TariffPricingMethod`).
- **CD_05_Complaint_Maintenance**: `ComplaintCategory`, `Complaint`, `ComplaintAssignment`, `ComplaintAttachment`, `ComplaintComment`, `ComplaintRating`, `ComplaintStatusHistory`, `BuildingAsset`, `MaintenanceSchedule`, `MaintenanceLog` (+ Enums: `ComplaintPriority`, `ComplaintStatus`, `AssignmentStatus`, `AttachmentStage`).
- **CD_06_Communication_Document**: `Announcement`, `Notification`, `BuildingDocument` (+ Enums: `AnnouncementTargetType`, `AnnouncementType`, `NotificationType`).
- **CD_07_Realtime_Chat**: `ChatRoom`, `ChatMember`, `ChatMessage`, `ChatMessageAttachment`, `ChatMessageRead`, `ChatPinnedMessage`, `ChatUserBlock` (+ Enums: `ChatRoomType`, `ChatMemberRole`, `ChatMessageType`, `ChatAttachmentKind`).
- **CD_08_Sync_And_Config**: `GoogleSheetsConfig`, `GoogleSheetsConflict`, `GoogleSheetsEntityMapping`, `GoogleSheetsSyncLog`, `GoogleSheetsSyncQueue`, `SystemSetting`, `ActivityLog`.
