# Модель данных DeviceKeeper

**Автор проекта:** Andarer (Артур Гиренко) · © 2026

Документ описывает целевую локальную модель данных. Room Entity и миграции будут добавляться вместе с реализацией.

## Сущности

### Device
- id: UUID / String
- name: String
- category: String
- manufacturer: String?
- model: String?
- serialNumber: String?
- imei: String? (необязательно; не выводить в публичные логи)
- acquiredAt: Date?
- status: DeviceStatus
- notes: String?
- createdAt / updatedAt

### Repair
- id
- deviceId
- title
- description
- priority
- status
- detectedAt
- diagnosis
- resolution
- estimatedCostMinor
- actualCostMinor
- currencyCode
- createdAt / updatedAt / completedAt?

### Part
- id
- name
- category
- manufacturer?
- partNumber?
- description?
- notes?
- createdAt / updatedAt

### DevicePart
Связующая таблица many-to-many: deviceId, partId, compatibilityNotes, verified.

### Seller
- id
- name
- website?
- contact?
- notes?
- reliabilityNote?

### SellerOffer
- id
- partId
- sellerId
- priceMinor
- currencyCode
- productUrl?
- availability
- checkedAt

### Purchase
- id
- title
- status
- createdAt
- orderedAt?
- completedAt?

### PurchaseItem
- id
- purchaseId
- partId
- sellerOfferId?
- quantity
- priceAtAddMinor
- currencyCode
- status

### PurchaseItemRepair
Связь позиции закупки с одним или несколькими ремонтами: purchaseItemId, repairId, allocatedQuantity.

## Связи

- Device 1 → N Repair.
- Device N ↔ N Part через DevicePart.
- Part 1 → N SellerOffer.
- Seller 1 → N SellerOffer.
- Purchase 1 → N PurchaseItem.
- PurchaseItem N ↔ N Repair через PurchaseItemRepair.

Одна позиция закупки может обслуживать несколько устройств или ремонтов. Поэтому нельзя жёстко привязывать товар только к одному устройству.

## Денежные значения

Хранить цену целым числом в минимальных единицах валюты и отдельным ISO-кодом валюты. Не использовать числа с плавающей точкой для расчётов.

## Целостность и резервирование

- Внешние ключи и индексы для связей.
- Миграции Room с тестами.
- Экспорт в версионированный JSON.
- Перед восстановлением проверять версию формата и целостность файла.
- Не включать IMEI и серийные номера в диагностические логи.
