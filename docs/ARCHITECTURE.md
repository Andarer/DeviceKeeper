# Архитектура DeviceKeeper

**Автор проекта:** Andarer · © 2026

## Технологический стек
- Kotlin, Android SDK (minSdk 24)
- Jetpack Compose + Material 3
- MVVM / однонаправленный поток данных
- Room / SQLite — локальная база данных
- Kotlin Flow — реактивное обновление интерфейса
- GitHub Actions — CI-сборка APK

## Слои приложения
- UI: Compose-экраны и навигация.
- Presentation: ViewModel и UI state; UI не обращается к БД напрямую.
- Domain: модели и сценарии предметной области.
- Data: Room DAO, сущности, репозитории и резервное копирование.

## Реализовано в v0.2.0
- Room database devicekeeper.db.
- DeviceEntity и DeviceDao.
- DeviceRepository.
- DevicesViewModel с Flow и поиском.
- Экран каталога: добавление, редактирование, удаление и поиск.
- Счётчик устройств на главной панели.

## Правила проектирования
1. Не связывать UI напрямую с Android-хранилищем или сетевыми API.
2. Использовать стабильные локальные идентификаторы.
3. Денежные значения хранить целыми числами в минимальных единицах валюты.
4. Не удалять историю ремонта вместе с устройством без явного решения.
5. Связь запчасти и устройства — many-to-many.
6. Сначала локальная надёжность, затем сетевые интеграции.
7. Не включать серийные номера в диагностические логи.

## Структура исходников
- data/DeviceRepository.kt
- data/local/DeviceEntity.kt
- data/local/DeviceDao.kt
- data/local/DeviceKeeperDatabase.kt
- presentation/devices/DevicesViewModel.kt
- MainActivity.kt
- ui/theme/

## Совместимость
Минимальная версия — Android 7.0 (API 24). Основное тестирование — OPPO A74 с Android 13.
