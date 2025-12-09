# Chat Application - Zalo PC Clone

Ứng dụng chat desktop được phát triển bằng JavaFX, mô phỏng giao diện và tính năng của Zalo PC với khả năng gửi tin nhắn, gọi video/voice, chia sẻ file và quản lý bạn bè.

## 🚀 Tính năng chính

### 💬 Chat & Tin nhắn

- **Gửi/nhận tin nhắn text** với giao diện bubble chat đẹp mắt
- **Hỗ trợ emoji** với bộ icon FontAwesome đầy đủ
- **Gửi file** (hình ảnh, video, tài liệu) với preview
- **Tìm kiếm tin nhắn** theo từ khóa
- **Xóa lịch sử trò chuyện** với xác nhận
- **Đánh dấu tin nhắn đã đọc** và hiển thị số tin nhắn chưa đọc

### 👥 Quản lý bạn bè

- **Đăng ký/Đăng nhập** tài khoản với mã hóa SHA-256
- **Gửi lời mời kết bạn** và quản lý danh sách bạn bè
- **Hiển thị trạng thái online/offline** real-time
- **Tìm kiếm bạn bè** theo tên
- **Cập nhật thông tin cá nhân** và avatar

### 📞 Cuộc gọi

- **Gọi video/voice** với giao diện call window
- **Lịch sử cuộc gọi** được lưu trữ
- **Điều khiển cuộc gọi**: tắt/bật mic, camera, loa ngoài

### 🎨 Giao diện

- **Giao diện hiện đại** với thiết kế Material Design
- **Sidebar phải** hiển thị media, file và tùy chọn
- **Responsive layout** với khả năng ẩn/hiện sidebar
- **Dark/Light theme** tùy chỉnh
- **Avatar tròn** và hiệu ứng hover đẹp mắt

## 🛠️ Công nghệ sử dụng

- **Java 11** - Ngôn ngữ lập trình chính
- **JavaFX 21** - Framework UI
- **Hibernate 5.6** - ORM cho database
- **MySQL 8.0** - Database
- **Maven** - Quản lý dependencies
- **Ikonli** - Icon library (FontAwesome)
- **Socket Programming** - Giao tiếp client-server

## 📋 Yêu cầu hệ thống

- Java 11 hoặc cao hơn
- MySQL 8.0
- Maven 3.6+
- IDE: IntelliJ IDEA, Eclipse, hoặc VS Code

## ⚙️ Cài đặt

### 1. Clone repository

```bash
git clone <repository-url>
cd CKi1
```

### 2. Cấu hình Database

1. Tạo database MySQL:

```sql
CREATE DATABASE CKIJAVA;
```

2. Cập nhật thông tin kết nối trong `demo/src/main/resources/hibernate.cfg.xml`:

```xml
<property name="hibernate.connection.username">your_username</property>
<property name="hibernate.connection.password">your_password</property>
```

### 3. Build và chạy ứng dụng

#### Sử dụng Maven:

```bash
cd demo
mvn clean compile
mvn javafx:run
```

#### Sử dụng IDE:

1. Import project vào IDE
2. Chạy class `com.example.App`

## 🏗️ Cấu trúc project

```
demo/
├── src/main/java/com/example/
│   ├── App.java                 # Entry point
│   ├── ChatClient.java          # Client socket
│   ├── ChatServer.java          # Server socket
│   ├── model/                   # Entity classes
│   │   ├── User.java           # User entity
│   │   ├── Friend.java         # Friend relationship
│   │   ├── Message.java        # Message entity
│   │   └── CallHistory.java    # Call history
│   ├── ui/                     # UI components
│   │   ├── LoginWindow.java    # Login screen
│   │   ├── RegisterWindow.java # Registration screen
│   │   ├── MainWindow.java     # Main chat window
│   │   ├── CallWindow.java     # Call interface
│   │   └── ChatConnection.java # Chat connection
│   └── util/
│       └── HibernateUtil.java  # Database utility
├── src/main/resources/
│   └── hibernate.cfg.xml       # Hibernate config
└── pom.xml                     # Maven config
```

## 🚀 Cách sử dụng

### 1. Khởi động Server

```bash
java -cp target/classes com.example.ChatServer
```

### 2. Chạy Client

- Chạy ứng dụng và đăng ký tài khoản mới
- Hoặc đăng nhập với tài khoản đã có

### 3. Sử dụng tính năng

- **Chat**: Chọn bạn bè và bắt đầu trò chuyện
- **Gửi file**: Click icon paperclip để chọn file
- **Gửi ảnh**: Click icon image để chọn ảnh
- **Gọi**: Click icon phone/video trong header chat
- **Tìm kiếm**: Sử dụng thanh tìm kiếm để tìm tin nhắn
- **Xóa lịch sử**: Click icon thùng rác trong input box

## 🔧 Cấu hình nâng cao

### Thay đổi port server

Chỉnh sửa trong `ChatServer.java`:

```java
private static final int PORT = 8080; // Thay đổi port mong muốn
```

### Thay đổi database

Cập nhật trong `hibernate.cfg.xml`:

```xml
<property name="hibernate.connection.url">jdbc:mysql://localhost:3306/your_database</property>
```

## 🐛 Troubleshooting

### Lỗi kết nối database

- Kiểm tra MySQL service đang chạy
- Xác nhận thông tin username/password đúng
- Đảm bảo database `CKIJAVA` đã được tạo

### Lỗi JavaFX

- Cài đặt JavaFX SDK
- Thêm VM options: `--module-path /path/to/javafx-sdk/lib --add-modules javafx.controls,javafx.fxml`

### Lỗi port đã sử dụng

- Thay đổi port trong `ChatServer.java`
- Hoặc tắt ứng dụng đang sử dụng port đó

## 📝 License

Project này được phát triển cho mục đích học tập và nghiên cứu.

## 👨‍💻 Tác giả

Được phát triển bởi sinh viên Nguyễn Quốc Bảo mã sinh viên 24IT020.

---

