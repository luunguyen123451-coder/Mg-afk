# Ghi chú merge: tự động hoá từ repo phụ → repo chính

Nền tảng: nhánh **chính** (`mg-afk-android-main`). Các tính năng tự động hoá dưới đây được port từ
nhánh phụ (`Mg-afk-main`), thích nghi với kiến trúc action-layer (`ui/actions/`) và theme của repo chính.

## Tính năng đã port

### 1. Watchlist tự động mua khi restock (hoàn chỉnh)
- Thêm item theo shop (Seed / Tool / Egg / Dawn / Snow / Thunder / Amber / Rain / Spooky) từ tab Shops.
- Mỗi khi event `ShopsChanged` về, `WatchlistManager` dọn cache theo shop vừa restock rồi mua hết
  stock còn lại của item đang theo dõi; lệnh `PurchaseShopItem` cách nhau 150 ms, có optimistic
  decrement + rollback 5 giây như mua tay.
- Thẻ **Watchlist** trong màn hình Shops: thêm/xoá chip, xuất/nhập JSON qua clipboard.
- Lưu bền qua DataStore (`mgafk.watchlist`), tự reset chu kỳ khi disconnect/reconnect, log ra Debug.

### 2. Auto Harvest (tự thu hoạch)
- Bật/tắt trong **Settings → Garden → Auto-harvest**.
- Điều kiện: cây size 100 (mature) + bộ lọc đột biến (No mutation / Any mutation / Specific tên
  mutation) + lọc loài (bỏ trống = mọi loài).
- Khi `GardenChanged` về, `GardenActions.runAutoHarvest` gửi `HarvestCrop` cho từng cây khớp điều
  kiện, cách nhau 350 ms, chống gửi lặp bằng key tạm (TTL 8 s) và xoá khi server xác nhận.

### 3. Trạm thời tiết — không cần port
Repo chính đã có sẵn dự báo thời tiết (`VersionFetcher.fetchGameWeather()` + `WeatherForecast` +
thẻ trạng thái), nên bản `/weather-station` riêng của repo phụ không được mang sang để tránh trùng lặp.

## Đã bỏ qua theo yêu cầu
- Chống vận rủi BLP (`BLPCounter`, `BadLuckCard`)
- Casino / Mini-games (`CasinoApi`, `CasinoViewModel`, `CasinoOAuthActivity`, thư mục `minigames/`)
- Remote control server (`service/RemoteControlServer.kt`, Ktor port 8080)
- Trigger tự đổi Pet Team (`TeamTrigger.kt`, `TeamTriggerManager.kt`)

## Thay đổi mã nguồn

File mới (4):
- `app/src/main/java/com/mgafk/app/data/model/WatchlistItem.kt`
- `app/src/main/java/com/mgafk/app/data/model/AutoHarvestConfig.kt`
- `app/src/main/java/com/mgafk/app/data/repository/WatchlistManager.kt`
- `app/src/main/java/com/mgafk/app/ui/screens/shops/WatchlistCard.kt`

File sửa (8):
- `data/model/AppSettings.kt` — thêm `autoHarvest: AutoHarvestConfig`
- `data/repository/SessionRepository.kt` — load/save watchlist
- `ui/actions/ShopActions.kt` — engine watchlist + mua giãn cách + rollback
- `ui/actions/ClientEventHandler.kt` — gắn watchlist vào `ShopsChanged`, auto-harvest vào `GardenChanged`
- `ui/actions/GardenActions.kt` — `runAutoHarvest()` + bộ lọc điều kiện
- `ui/MainViewModel.kt` — state watchlist, CRUD, export/import JSON, reset khi disconnect
- `ui/screens/shops/ShopsScreen.kt` — gắn `WatchlistCard`
- `ui/screens/settings/SettingsCards.kt` — bật auto-harvest + bộ lọc trong thẻ Garden

## Lưu ý build
- Không thêm dependency mới (chỉ dùng OkHttp/kotlinx-serialization/Compose sẵn có).
- Cần Android Studio (JDK 17, SDK 35) để build: `./gradlew assembleDebug`.
- Logic mua/watchlist không phụ thuộc catalogue mới: dùng `itemTypes` game gửi kèm như các lệnh mua tay.
