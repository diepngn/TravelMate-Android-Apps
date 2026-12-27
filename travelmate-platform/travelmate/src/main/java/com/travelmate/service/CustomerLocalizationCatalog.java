package com.travelmate.service;

import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * CustomerLocalizationCatalog — Central exact VI -> EN catalog for seeded TravelMate
 * destinations, amenities, vouchers, accommodations, rooms, tours, itineraries, and travel guides.
 */
final class CustomerLocalizationCatalog {

    static final Map<String, String> CITY_VI_TO_EN;
    static final Map<String, String> EXACT_VI_TO_EN;

    static {
        Map<String, String> cities = new LinkedHashMap<>();
        cities.put("Đà Lạt", "Da Lat");
        cities.put("Nha Trang", "Nha Trang");
        cities.put("Đà Nẵng", "Da Nang");
        cities.put("Hội An", "Hoi An");
        cities.put("Phú Quốc", "Phu Quoc");
        cities.put("Hà Nội", "Hanoi");
        cities.put("TP. Hồ Chí Minh", "Ho Chi Minh City");
        cities.put("Hồ Chí Minh", "Ho Chi Minh City");
        cities.put("Hạ Long", "Ha Long");
        cities.put("Quảng Ninh", "Quang Ninh");
        cities.put("Sa Pa", "Sa Pa");
        cities.put("Vũng Tàu", "Vung Tau");
        cities.put("Cần Thơ", "Can Tho");
        cities.put("Mũi Né", "Mui Ne");
        cities.put("Ninh Bình", "Ninh Binh");
        cities.put("Hà Giang", "Ha Giang");
        cities.put("Yên Bái", "Yen Bai");
        cities.put("Sơn La", "Son La");
        cities.put("Lào Cai", "Lao Cai");
        cities.put("Dĩ An", "Di An");
        cities.put("Bình Dương", "Binh Duong");
        cities.put("Đà Lạt - Nha Trang", "Da Lat - Nha Trang");
        cities.put("Đà Nẵng – Hội An", "Da Nang - Hoi An");
        cities.put("Hạ Long - Quảng Ninh", "Ha Long - Quang Ninh");
        cities.put("Sa Pa - Lào Cai", "Sa Pa - Lao Cai");
        cities.put("Tràng An – Tam Cốc – Hang Múa", "Trang An - Tam Coc - Hang Mua");
        cities.put("Đà Nẵng – Phố cổ Hội An", "Da Nang - Hoi An Ancient Town");
        CITY_VI_TO_EN = Collections.unmodifiableMap(cities);

        Map<String, String> m = new HashMap<>(512);
        putAmenities(m);
        putDestinations(m);
        putVouchers(m);
        putToursAndCategories(m);
        putTourItinerariesAndSegments(m);
        putTravelPosts(m);
        putAccommodations(m);
        putRooms(m);
        putReviewsAndGalleryCaptions(m);
        EXACT_VI_TO_EN = Collections.unmodifiableMap(m);
    }

    private CustomerLocalizationCatalog() {
    }

    private static void putAmenities(Map<String, String> m) {
        m.put("Tiện ích chung", "General");
        m.put("Phòng ngủ", "Bedroom");
        m.put("Phòng tắm", "Bathroom");
        m.put("Bếp & Ăn uống", "Kitchen & Dining");
        m.put("Đặc biệt", "Highlights");

        m.put("WiFi miễn phí", "Free Wi-Fi");
        m.put("Hồ bơi chung", "Shared Pool");
        m.put("Bãi đỗ xe", "Parking");
        m.put("Nhà hàng", "Restaurant");
        m.put("Spa / Massage", "Spa & Massage");
        m.put("Phòng gym", "Fitness Center");
        m.put("Bar / Café", "Bar & Cafe");
        m.put("Thang máy", "Elevator");
        m.put("Máy lạnh", "Air Conditioning");
        m.put("TV màn hình phẳng", "Flat-screen TV");
        m.put("Tủ lạnh mini", "Mini Fridge");
        m.put("Bàn làm việc", "Work Desk");
        m.put("Két an toàn", "In-room Safe");
        m.put("Ổ cắm quốc tế", "Universal Power Outlets");
        m.put("Phòng tắm riêng", "Private Bathroom");
        m.put("Bồn tắm nằm", "Bathtub");
        m.put("Vòi sen đứng", "Walk-in Shower");
        m.put("Máy sấy tóc", "Hairdryer");
        m.put("Đồ dùng cá nhân", "Toiletries");
        m.put("Bếp riêng", "Private Kitchen");
        m.put("Tủ lạnh đầy đủ", "Full-size Refrigerator");
        m.put("Máy pha cà phê", "Coffee Maker");
        m.put("Lò vi sóng", "Microwave");
        m.put("Ấm đun nước", "Electric Kettle");
        m.put("Bữa sáng miễn phí", "Free Breakfast");
        m.put("Ban công riêng", "Private Balcony");
        m.put("View biển", "Ocean View");
        m.put("View núi / đồi", "Mountain / Hill View");
        m.put("Hồ bơi riêng", "Private Pool");
        m.put("BBQ / Bếp nướng", "BBQ Grill");
        m.put("Sân vườn riêng", "Private Garden");
    }

    private static void putDestinations(Map<String, String> m) {
        m.put("Thị trấn vùng cao nổi tiếng với ruộng bậc thang.", "Highland town renowned for terraced rice fields and misty peaks.");
        m.put("Cửa ngõ vùng Tây Bắc, gắn với Sa Pa và Fansipan.", "Northwest gateway connected to Sa Pa and Mount Fansipan.");
        m.put("Cung đường núi đá và trải nghiệm phượt miền Bắc.", "Dramatic limestone passes and iconic northern mountain routes.");
        m.put("Tràng An, Tam Cốc và cảnh quan núi đá vôi.", "Trang An, Tam Coc waterways, and towering karst limestone scenery.");
        m.put("Thủ đô nghìn năm văn hiến.", "Vietnam's thousand-year cultural capital.");
        m.put("Hạ Long, Bái Tử Long và các trải nghiệm biển đảo miền Bắc.", "Ha Long Bay, Bai Tu Long, and northern island cruises.");
        m.put("Ruộng bậc thang, hồ Thác Bà và cảnh sắc Tây Bắc.", "Golden rice terraces, Thac Ba Lake, and Northwest landscapes.");
        m.put("Mộc Châu, Tà Xùa và cao nguyên xanh mát.", "Moc Chau tea hills, Ta Xua cloud hunting, and cool green plateaus.");
        m.put("Thành phố ngàn hoa, khí hậu mát mẻ quanh năm.", "City of Eternal Spring with pine hills, blooms, and cool weather.");
        m.put("Thành phố biển nổi tiếng với resort và đảo đẹp.", "Coastal city known for vibrant bays, resorts, and island hopping.");
        m.put("Thành phố biển hiện đại, gần Hội An và Huế.", "Modern coastal hub close to Hoi An Ancient Town and Hue.");
        m.put("Phố cổ, đèn lồng và văn hóa miền Trung.", "UNESCO ancient town famed for lantern-lit streets and heritage.");
        m.put("Đảo nghỉ dưỡng biển phía Nam.", "Southern tropical island getaway with turquoise beaches and resorts.");
        m.put("Trung tâm đô thị, mua sắm và ẩm thực sôi động.", "Vietnam's energetic metropolis for dining, shopping, and nightlife.");
        m.put("Thành phố biển gần Sài Gòn với hải sản tươi ngon và bãi tắm sạch", "Coastal getaway near Saigon with fresh seafood and sandy beaches.");
        m.put("Thủ phủ miền Tây với chợ nổi Cái Răng và ẩm thực sông nước", "Mekong Delta hub featuring Cai Rang floating market and river cuisine.");
        m.put("Làng chài biển với đồi cát bay và kite surfing nổi tiếng", "Fishing village coastline famous for red sand dunes and kitesurfing.");
    }

    private static void putVouchers(Map<String, String> m) {
        m.put("Ưu đãi Hè 10%", "Summer 10% Off");
        m.put("Giảm 10% tối đa 500.000đ cho mọi đặt phòng mùa hè.", "10% off (up to 500,000 VND) on all summer room bookings.");
        m.put("Chào mừng 50K", "Welcome 50K Off");
        m.put("Giảm 50.000đ cho đặt phòng đầu tiên — áp dụng đơn tối thiểu 200.000đ.", "Save 50,000 VND on your first stay (min. spend 200,000 VND).");
        m.put("Ưu đãi TravelMate", "TravelMate Privilege");
        m.put("Giảm 15% tối đa 1.000.000đ cho đặt phòng Resort hoặc Villa cao cấp.", "15% off (up to 1,000,000 VND) for luxury Resort or Villa bookings.");
        m.put("LATA Hotel Ưu Đãi 20%", "LATA Hotel 20% Off");
        m.put("Voucher kho Hotel: giảm 20% cho phòng được đối tác chọn áp dụng.", "Hotel pool voucher: 20% off selected partner rooms.");
        m.put("Vinpearl Giảm 100K", "Vinpearl 100K Off");
        m.put("Voucher kho Resort: giảm 100.000đ cho phòng được đối tác chọn áp dụng.", "Resort pool voucher: 100,000 VND off selected rooms.");
        m.put("Anam Villa Ưu Đãi 15%", "Anam Villa 15% Off");
        m.put("Voucher kho Villa: giảm 15% tối đa 1.200.000đ cho căn được chọn áp dụng.", "Villa pool voucher: 15% off (up to 1,200,000 VND) on selected villas.");
        m.put("Hoa Lư Giảm 50K", "Hoa Lu 50K Off");
        m.put("Voucher kho Homestay: giảm 50.000đ cho phòng được chọn áp dụng.", "Homestay pool voucher: 50,000 VND off selected rooms.");
        m.put("Admin phát hành - Hotel 100K", "Hotel Partner 100K Off");
        m.put("Voucher kho cho đối tác Hotel gắn vào phòng phù hợp.", "Partner hotel voucher valid on eligible rooms.");
        m.put("Admin phát hành - Resort 150K", "Resort Partner 150K Off");
        m.put("Voucher kho cho đối tác Resort gắn vào phòng/căn phù hợp.", "Partner resort voucher valid on eligible rooms/villas.");
        m.put("Admin phát hành - Villa 200K", "Villa Partner 200K Off");
        m.put("Voucher kho cho đối tác Villa gắn vào căn phù hợp.", "Partner villa voucher valid on eligible villas.");
        m.put("Admin phát hành - Homestay 50K", "Homestay Partner 50K Off");
        m.put("Voucher kho cho đối tác Homestay gắn vào phòng phù hợp.", "Partner homestay voucher valid on eligible rooms.");
        m.put("Admin phát hành - Toàn bộ phòng 80K", "All-Stay Partner 80K Off");
        m.put("Voucher kho chung cho mọi loại đối tác.", "Shared pool voucher applicable across participating properties.");
        m.put("Ưu đãi khách sạn 10%", "Hotel 10% Offer");
        m.put("Giảm 10% cho phòng khách sạn được đối tác chọn áp dụng.", "10% off selected partner hotel rooms.");
        m.put("Đặt sớm tiết kiệm 10%", "Early Bird 10% Off");
        m.put("Giảm 10% cho khách đặt phòng trước ngày lưu trú.", "10% off advance room reservations.");
        m.put("Kỳ nghỉ linh hoạt 10%", "Flexible Stay 10% Off");
        m.put("Giảm 10% cho phòng/căn được đối tác bật khuyến mãi.", "10% off participating partner rooms and units.");
        m.put("Cuối tuần giảm 15%", "Weekend Escape 15% Off");
        m.put("Giảm 15% cho lịch lưu trú cuối tuần tại phòng/căn được chọn.", "15% off weekend stays at selected properties.");
        m.put("Gia đình vui hè 15%", "Family Summer 15% Off");
        m.put("Giảm 15% cho nhóm khách gia đình đặt phòng/căn phù hợp.", "15% off eligible family-friendly stays.");
        m.put("Giảm 100K đặt phòng", "100K Room Discount");
        m.put("Giảm trực tiếp 100.000đ cho đơn đặt phòng đủ điều kiện.", "Instant 100,000 VND off qualifying room bookings.");
        m.put("Ở 2 đêm giảm 150K", "2+ Nights 150K Off");
        m.put("Giảm trực tiếp 150.000đ cho kỳ nghỉ từ 2 đêm.", "Instant 150,000 VND off stays of 2 nights or more.");
        m.put("Kỳ nghỉ cao cấp giảm 200K", "Luxury Stay 200K Off");
        m.put("Giảm trực tiếp 200.000đ cho đơn đặt phòng/căn giá trị cao.", "Instant 200,000 VND off premium bookings.");
        m.put("Ưu đãi Tour Du Lịch TravelMate -10%", "TravelMate Tour Offer -10%");
        m.put("Giảm 10% (tối đa 300.000đ) khi đặt Tour du lịch TravelMate.", "Save 10% (up to 300,000 VND) when booking any TravelMate tour.");
        m.put("Ưu đãi Combo Tour & Lưu Trú -15%", "Combo Tour & Stay Offer -15%");
        m.put("Giảm 15% (tối đa 500.000đ) cho gói Combo Tour & Khách sạn/Resort TravelMate.", "Save 15% (up to 500,000 VND) on TravelMate Tour & Hotel/Resort combos.");
    }

    private static void putToursAndCategories(Map<String, String> m) {
        m.put("Khám phá trong ngày", "Day Discovery");
        m.put("Tour tham quan linh hoạt trong ngày, đón trả tại trung tâm hoặc khách sạn.", "Flexible single-day sightseeing tours with central or hotel pickup.");
        m.put("Liên tuyến & Nghỉ dưỡng", "Multi-Stop & Retreat");
        m.put("Hành trình dài ngày qua một hoặc nhiều điểm đến với chặng lưu trú liên kết.", "Multi-day journeys across one or more destinations with curated partner stays.");
        m.put("Combo Tour & Lưu trú", "Tour & Stay Combos");
        m.put("Gói kết hợp trọn vẹn lịch trình trải nghiệm và phòng nghỉ dưỡng đối tác.", "All-in-one packages combining guided itineraries and partner accommodations.");
        m.put("Thiên nhiên & Văn hóa", "Nature & Culture");
        m.put("Trải nghiệm cao nguyên, biển đảo, văn hóa địa phương đặc sắc.", "Curated highland, island, and authentic local heritage experiences.");

        m.put("Tour trong ngày", "Day Tour");
        m.put("Tour nhiều ngày có lưu trú", "Multi-Day Stay Tour");
        m.put("Combo tour & lưu trú", "Tour & Stay Combo");

        m.put("Đà Lạt 1 Ngày: Săn Mây Đồi Chè Cầu Đất & Thác Datanla", "Da Lat 1-Day: Cau Dat Tea Hill Cloud Hunt & Datanla Falls");
        m.put("Hành trình trong ngày khám phá điểm nhấn thiên nhiên và kiến trúc đặc sắc tại Đà Lạt, có thể ghép cùng khách đang lưu trú sẵn.", "Full-day highlights exploring Da Lat's misty highlands and waterfalls—easy to pair with your current hotel stay.");
        m.put("Phù hợp cho khách du lịch đang nghỉ dưỡng tại khách sạn/homestay ở Đà Lạt muốn đi trọn các điểm nổi bật trong ngày mà không cần đổi chỗ ở.", "Ideal for travelers already staying in Da Lat who want a curated day trip covering top sights without changing hotels.");
        m.put("Đồi chè Cầu Đất, Thác Datanla, Đường Hầm Điêu Khắc, Hồ Tuyền Lâm", "Cau Dat Tea Hill, Datanla Waterfall, Clay Tunnel, Tuyen Lam Lake");
        m.put("Xe đưa đón nội thành Đà Lạt, hướng dẫn viên, vé tham quan theo chương trình, bữa trưa cơm lam gà nướng, nước suối.", "Da Lat city hotel transfers, tour guide, attraction tickets, grilled chicken bamboo-rice lunch, bottled water.");
        m.put("Chi phí máng trượt thác Datanla khứ hồi, đồ uống cá nhân, lưu trú qua đêm.", "Datanla alpine coaster round-trip ticket, personal drinks, overnight accommodation.");
        m.put("Miễn phí hủy trước giờ khởi hành 24 giờ; hủy sát giờ phụ thu 50% giá vé.", "Free cancellation up to 24 hours before departure; 50% fee for late cancellation.");
        m.put("Xe du lịch 16 chỗ đón trả tận khách sạn trung tâm", "16-seat tourist van with central hotel pickup and drop-off");

        m.put("Nghỉ Dưỡng Cao Nguyên Đà Lạt 3 Ngày 2 Đêm: Rừng Thông & Hồ Tuyền Lâm", "Da Lat Highland Escape 3D2N: Pine Forests & Tuyen Lam Lake");
        m.put("Trọn gói 3N2Đ từ TP.HCM đi Đà Lạt, liên kết trực tiếp quỹ phòng thực tế tại các khách sạn, villa và homestay đối tác ở Đà Lạt.", "3D2N retreat from Ho Chi Minh City to Da Lat paired directly with live room availability at partner hotels, villas, and homestays.");
        m.put("Lịch trình cân đối giữa trải nghiệm Langbiang, Hồ Xuân Hương, vườn hoa và thời gian thư giãn tại cơ sở lưu trú chuẩn TravelMate.", "Balanced itinerary blending Langbiang Peak, Xuan Huong Lake, botanical gardens, and unhurried resort time.");
        m.put("Đỉnh Langbiang, Chợ đêm Đà Lạt, Vườn ánh sáng Lumiere, Thung lũng Tình Yêu", "Langbiang Summit, Da Lat Night Market, Lumiere Light Garden, Valley of Love");
        m.put("Xe vận chuyển khứ hồi, hướng dẫn viên, vé vào cổng các điểm tham quan, 02 bữa sáng & 03 bữa chính.", "Round-trip coach transfers, tour guide, entrance tickets, 2 breakfasts & 3 main meals.");
        m.put("Chi phí phòng lưu trú tính theo hạng phòng khách chọn từ danh sách liên kết, chi phí cá nhân.", "Accommodation rate according to selected partner room category, personal expenses.");
        m.put("Miễn phí hủy trước ngày khởi hành 72 giờ; hủy trong 24-72 giờ thu 30% giá trị đơn.", "Free cancellation up to 72 hours before departure; 30% fee within 24–72 hours.");
        m.put("Xe giường nằm Limousine khứ hồi + xe tham quan tại Đà Lạt", "Round-trip VIP Limousine sleeper + local sightseeing shuttle");

        m.put("Liên Tuyến Hoa & Biển: Đà Lạt – Vịnh Nha Trang 4 Ngày 3 Đêm", "Highland to Coast 4D3N: Da Lat & Nha Trang Bay");
        m.put("Tour liên tuyến 2 điểm đến nổi bật: 2 đêm nghỉ tại Đà Lạt mát lành và 1 đêm nghỉ dưỡng resort/khách sạn ven biển Nha Trang.", "Two-destination circuit: 2 cool highland nights in Da Lat followed by 1 seaside night in Nha Trang.");
        m.put("Thiết kế theo mô hình nhiều chặng lưu trú: Ngày 1-3 lưu trú Đà Lạt (2 đêm), Ngày 3-4 di chuyển qua đèo Khánh Lê lưu trú tại Nha Trang (1 đêm).", "Multi-segment itinerary: Days 1–3 stay 2 nights in Da Lat, then cross Khanh Le Pass for 1 coastal night in Nha Trang.");
        m.put("Đà Lạt ngàn hoa, Đèo Khánh Lê, Tháp Bà Ponagar, Vịnh Nha Trang", "Floral Da Lat, Khanh Le Scenic Pass, Po Nagar Cham Towers, Nha Trang Bay");
        m.put("Xe du lịch máy lạnh suốt tuyến, hướng dẫn viên, vé tham quan, 04 bữa ăn chính.", "Air-conditioned tour coach throughout, tour guide, attraction admissions, 4 main meals.");
        m.put("Chi phí phòng tại chặng Đà Lạt & chặng Nha Trang theo hạng phòng khách chọn, dịch vụ lặn biển.", "Segment accommodation in Da Lat & Nha Trang based on your chosen room class, optional scuba diving.");
        m.put("Miễn phí hủy trước 5 ngày (120 giờ); hủy trước 48-120 giờ tính 30% phí.", "Free cancellation up to 5 days (120h) ahead; 30% fee between 48–120 hours.");
        m.put("Xe du lịch Universe 29 chỗ suốt tuyến", "29-seat Universe coach throughout");

        m.put("Kỳ Nghỉ Đảo Ngọc Phú Quốc 3 Ngày 2 Đêm: Cano 4 Đảo & Bãi Kem", "Phu Quoc Island Retreat 3D2N: 4-Island Boat & Kem Beach");
        m.put("Gói combo trọn vẹn tour đảo ngọc Phú Quốc kết hợp đặt phòng resort/villa trên hệ thống TravelMate chỉ trong 1 lần thanh toán.", "Complete Phu Quoc island-hopping tour bundled with partner resort or villa stays in one seamless booking.");
        m.put("Khách tự do lựa chọn cơ sở lưu trú và hạng phòng phù hợp trong danh sách resort/villa đối tác tại Phú Quốc.", "Choose your preferred beachfront resort or private villa directly from our verified Phu Quoc partners.");
        m.put("Tour cano 4 đảo An Thới, Cầu Hôn Sunset Town, Grand World", "An Thoi 4-Island speedboat tour, Kiss Bridge Sunset Town, Grand World");
        m.put("Xe đón tiễn sân bay, cano tham quan 4 đảo, bữa trưa hải sản trên đảo, chụp ảnh flycam.", "Airport transfers, 4-island speedboat excursion, island seafood lunch, drone photography.");
        m.put("Vé máy bay khứ hồi, tiền phòng chọn theo combo lưu trú.", "Round-trip airfare, room rate per selected combo tier.");
        m.put("Miễn phí hủy trước 96 giờ; hủy trễ hơn giữ 30% giá trị combo.", "Free cancellation up to 96 hours prior; 30% fee applies later.");
        m.put("Đón tiễn sân bay Phú Quốc + cano cao tốc 4 đảo", "Phu Quoc Airport transfers + 4-island speedboat");

        m.put("Vịnh Di Sản Hạ Long 2 Ngày 1 Đêm: Du Thuyền Vịnh Lan Hạ & Bãi Cháy", "Ha Long Heritage Bay 2D1N: Lan Ha Cruise & Bai Chay");
        m.put("Trải nghiệm du thuyền vịnh Hạ Long – Lan Hạ kết hợp nghỉ dưỡng khách sạn/resort hướng vịnh sang trọng.", "Sail across Ha Long & Lan Ha bays paired with a luxury bayfront hotel or resort stay.");
        m.put("Tham quan hang Sửng Sốt, đảo Ti Tốp, chèo kayak trên vịnh Lan Hạ và nghỉ dưỡng cao cấp bên bờ vịnh.", "Explore Sung Sot Cave, Ti Top Island, kayak Lan Ha Bay, and unwind at a coastal resort.");
        m.put("Du thuyền Vịnh Hạ Long, hang Sửng Sốt, kayak vịnh Lan Hạ, phố biển Bãi Cháy", "Ha Long Bay cruise, Sung Sot Cave, Lan Ha Bay kayaking, Bai Chay promenade");
        m.put("Xe đưa đón khứ hồi Hà Nội – Hạ Long, vé vịnh, bữa trưa hải sản trên tàu, HDV.", "Hanoi–Ha Long round-trip shuttle, bay passes, seafood lunch aboard cruise, tour guide.");
        m.put("Chi phí phòng lưu trú lựa chọn theo combo.", "Selected combo accommodation rate.");
        m.put("Miễn phí hủy trước 72 giờ; hủy muộn hơn áp dụng phí 30%.", "Free cancellation up to 72 hours ahead; 30% fee applies thereafter.");
        m.put("Limousine Hà Nội – Hạ Long & du thuyền tham quan vịnh", "Hanoi–Ha Long Limousine & scenic bay cruise");

        m.put("Chạm Mây Tây Bắc Sa Pa 3 Ngày 2 Đêm: Đỉnh Fansipan & Thung Lũng Mường Hoa", "Sa Pa Cloud Peaks 3D2N: Fansipan Summit & Muong Hoa Valley");
        m.put("Chinh phục Nóc nhà Đông Dương Fansipan, khám phá bản Cát Cát và nghỉ dưỡng giữa thung lũng mây.", "Conquer Indochina's roof at Fansipan, visit Cat Cat Village, and stay overlooking misty terraces.");
        m.put("Hành trình 3 ngày 2 đêm từ Hà Nội đi Sa Pa bằng xe cabin đôi cao cấp, kết hợp phòng khách sạn hoặc homestay săn mây.", "3D2N journey from Hanoi via VIP sleeper cabin bus paired with mountain-view hotels or homestays.");
        m.put("Đỉnh Fansipan 3.143m, bản Cát Cát, Thung lũng Mường Hoa, Cầu Kính Rồng Mây", "Fansipan Peak 3,143m, Cat Cat Village, Muong Hoa Valley, Rong May Glass Bridge");
        m.put("Xe cabin khứ hồi, vé cáp treo khứ hồi Fansipan, vé tham quan bản Cát Cát, HDV.", "Round-trip cabin bus, Fansipan round-trip cable car ticket, Cat Cat Village entry, tour guide.");
        m.put("Chi phí lưu trú chọn theo chặng combo.", "Accommodation rate per selected combo stay.");
        m.put("Miễn phí hủy trước 72 giờ.", "Free cancellation up to 72 hours before departure.");
        m.put("Xe cabin cao cấp Hà Nội – Sa Pa & xe điện tham quan", "VIP cabin coach Hanoi–Sa Pa & local electric buggy");

        m.put("Hành Trình Di Sản Miền Trung: Đà Nẵng – Bà Nà Hills – Hội An 3 Ngày 2 Đêm", "Central Heritage 3D2N: Da Nang, Ba Na Hills & Hoi An");
        m.put("Check-in Cầu Vàng Bà Nà Hills, tắm biển Mỹ Khê và dạo phố cổ Hội An lung linh đèn lồng.", "Walk the Golden Bridge at Ba Na Hills, relax at My Khe Beach, and stroll lantern-lit Hoi An.");
        m.put("Hành trình 3 ngày 2 đêm nối liền hai điểm đến nổi tiếng miền Trung với 1 đêm resort biển Đà Nẵng và 1 đêm phố cổ Hội An.", "3D2N coastal-heritage journey pairing 1 beachfront night in Da Nang with 1 ancient-town night in Hoi An.");
        m.put("Cầu Vàng Bà Nà Hills, Biển Mỹ Khê, Ngũ Hành Sơn, Phố cổ Hội An về đêm", "Ba Na Hills Golden Bridge, My Khe Beach, Marble Mountains, Hoi An Lantern Town");
        m.put("Xe du lịch suốt tuyến, vé cáp treo Bà Nà Hills, vé tham quan Hội An, HDV bản địa.", "Air-conditioned transport throughout, Ba Na Hills cable car, Hoi An heritage pass, local guide.");
        m.put("Vé máy bay và tiền phòng lựa chọn theo từng chặng.", "Flights and accommodation rate selected per stop.");
        m.put("Xe du lịch đời mới đón tiễn sân bay Đà Nẵng", "Modern coach with Da Nang Airport pickup and drop-off");

        m.put("Di Sản Tràng An – Tam Cốc Ninh Bình 2 Ngày 1 Đêm: Du Ngoạn Sông Xanh", "Ninh Binh Karst Discovery 2D1N: Trang An & Tam Coc Boats");
        m.put("Ngồi thuyền nan xuôi dòng Ngô Đồng qua Tam Cốc, chinh phục Hang Múa và nghỉ dưỡng giữa thung lũng núi đá vôi.", "Glide by sampan through Tam Coc's Ngo Dong River, climb Hang Mua Peak, and stay amidst karst cliffs.");
        m.put("Chuyến đi thư giãn cuối tuần từ Hà Nội đến vùng đất Cố đô Hoa Lư, hòa mình vào thiên nhiên Tràng An và Tam Cốc.", "Relaxing weekend escape from Hanoi to Ancient Capital Hoa Lu, Trang An, and Tam Coc.");
        m.put("Danh thắng Tràng An, Đỉnh Hang Múa, Cố đô Hoa Lư, Thuyền nan Tam Cốc", "Trang An Landscape Complex, Hang Mua Peak, Hoa Lu Ancient Capital, Tam Coc Sampan");
        m.put("Xe khứ hồi, vé thuyền Tràng An, vé Hang Múa, đặc sản cơm cháy dê núi.", "Round-trip transport, Trang An boat ticket, Hang Mua entry, local crispy rice & mountain goat feast.");
        m.put("Chi phí lưu trú tùy chọn tại homestay/villa Ninh Bình.", "Optional stay rate at Ninh Binh homestays or villas.");
        m.put("Miễn phí hủy trước 48 giờ.", "Free cancellation up to 48 hours before departure.");
        m.put("Xe Limousine Hà Nội – Ninh Bình & xe đạp dạo làng quê", "Hanoi–Ninh Binh Limousine & countryside bicycles");
    }

    private static void putTourItinerariesAndSegments(Map<String, String> m) {
        // Stay segments
        m.put("Chặng 1: Lưu trú 2 đêm tại Đà Lạt", "Segment 1: 2 Nights Stay in Da Lat");
        m.put("Nhận phòng ngày 1, trả phòng sáng ngày 3", "Check-in Day 1, check-out morning Day 3");
        m.put("Chặng 1: 2 đêm nghỉ tại Đà Lạt", "Segment 1: 2 Nights in Da Lat");
        m.put("Check-in ngày 1, check-out sáng ngày 3 để di chuyển Nha Trang", "Check-in Day 1, check-out morning Day 3 for transfer to Nha Trang");
        m.put("Chặng 2: 1 đêm nghỉ tại Nha Trang", "Segment 2: 1 Night in Nha Trang");
        m.put("Check-in ngày 3 tại Nha Trang, check-out ngày 4", "Check-in Day 3 in Nha Trang, check-out Day 4");
        m.put("Chặng 1: 2 đêm nghỉ dưỡng Phú Quốc", "Segment 1: 2 Nights Resort Stay in Phu Quoc");
        m.put("Nghỉ dưỡng trọn gói theo lịch bay/cano", "Full-board leisure aligned with flight and boat schedule");
        m.put("Chặng 1: Nghỉ dưỡng 1 đêm tại Hạ Long", "Segment 1: 1 Night Coastal Stay in Ha Long");
        m.put("Nhận phòng ngày 1, trả phòng trưa ngày 2", "Check-in Day 1, check-out noon Day 2");
        m.put("Chặng 1: Lưu trú 2 đêm tại Sa Pa", "Segment 1: 2 Nights Stay in Sa Pa");
        m.put("Nhận phòng ngày 1, trả phòng trưa ngày 3", "Check-in Day 1, check-out noon Day 3");
        m.put("Chặng 1: Lưu trú 1 đêm tại Đà Nẵng", "Segment 1: 1 Night Stay in Da Nang");
        m.put("Nhận phòng ngày 1, trả phòng sáng ngày 2", "Check-in Day 1, check-out morning Day 2");
        m.put("Chặng 2: Lưu trú 1 đêm tại Hội An", "Segment 2: 1 Night Stay in Hoi An");
        m.put("Nhận phòng ngày 2, trả phòng trưa ngày 3", "Check-in Day 2, check-out noon Day 3");
        m.put("Chặng 1: Lưu trú 1 đêm tại Ninh Bình", "Segment 1: 1 Night Stay in Ninh Binh");

        // Departure meeting points
        m.put("Đón tại các khách sạn trung tâm Đà Lạt", "Pickup at central Da Lat hotels");
        m.put("Quảng trường Lâm Viên / đón tận khách sạn", "Lam Vien Square or direct hotel pickup");
        m.put("234 Phạm Ngũ Lão, Quận 1, TP.HCM", "234 Pham Ngu Lao, District 1, Ho Chi Minh City");
        m.put("Bến xe Miền Tây / Quận 1, TP.HCM", "Mien Tay Bus Terminal or District 1, HCMC");
        m.put("Nhà Văn Hóa Thanh Niên, Quận 1, TP.HCM", "Youth Cultural House, District 1, HCMC");
        m.put("Sân bay Quốc tế Phú Quốc (PQC)", "Phu Quoc International Airport (PQC)");
        m.put("Nhà hát Lớn Hà Nội", "Hanoi Opera House");
        m.put("162 Trần Quang Khải, Hoàn Kiếm, Hà Nội", "162 Tran Quang Khai, Hoan Kiem, Hanoi");
        m.put("Sân bay Quốc tế Đà Nẵng (DAD)", "Da Nang International Airport (DAD)");
        m.put("Phố cổ Hà Nội", "Hanoi Old Quarter");

        // Meals
        m.put("Sáng", "Breakfast");
        m.put("Trưa", "Lunch");
        m.put("Tối", "Dinner");
        m.put("Sáng, Trưa", "Breakfast, Lunch");
        m.put("Trưa, Tối", "Lunch, Dinner");
        m.put("Sáng, Trưa, Tối", "Breakfast, Lunch, Dinner");

        // Itinerary days
        m.put("Ngày 1: Cầu Đất - Thác Datanla - Đường Hầm Điêu Khắc", "Day 1: Cau Dat - Datanla Falls - Clay Tunnel");
        m.put("07:30 đón khách tại trung tâm Đà Lạt hoặc khách sạn thuộc hệ thống TravelMate. Chiều 17:00 đưa khách về lại điểm đón.", "07:30 pickup from central Da Lat or partner hotels; return to drop-off point by 17:00.");
        m.put("Ngày 1: TP.HCM - Đà Lạt - Check-in Lưu Trú - Chợ Đêm", "Day 1: HCMC - Da Lat - Hotel Check-in - Night Market");
        m.put("Quảng trường Lâm Viên, Hồ Xuân Hương, Chợ đêm Đà Lạt", "Lam Vien Square, Xuan Huong Lake, Da Lat Night Market");
        m.put("Khởi hành buổi sáng lên cao nguyên Lâm Viên, nhận phòng tại khách sạn liên kết ở Đà Lạt và khám phá ẩm thực chợ đêm.", "Morning ascent to the Lam Vien Plateau, check in at your Da Lat partner hotel, and explore street food at the night market.");
        m.put("Ngày 2: Săn Mây Cầu Đất - Đỉnh Langbiang - Giao Lưu Cồng Chiêng", "Day 2: Cau Dat Cloud Hunt - Langbiang Peak - Gong Culture");
        m.put("Đồi chè Cầu Đất, Khu du lịch Langbiang, Làng hoa Vạn Thành", "Cau Dat Tea Hill, Langbiang Mountain, Van Thanh Flower Village");
        m.put("Trải nghiệm thiên nhiên cao nguyên trọn ngày, tối tự do nghỉ dưỡng tại khách sạn ở Đà Lạt.", "Full day in the pine highlands followed by a relaxing evening back at your hotel.");
        m.put("Ngày 3: Trả Phòng - Thiền Viện Trúc Lâm - Về TP.HCM", "Day 3: Check-out - Truc Lam Monastery - Return to HCMC");
        m.put("Thiền viện Trúc Lâm, Hồ Tuyền Lâm, Mua sắm đặc sản", "Truc Lam Zen Monastery, Tuyen Lam Lake, Local Specialty Market");
        m.put("Trả phòng khách sạn buổi sáng, viếng Thiền viện Trúc Lâm rồi khởi hành về lại TP. Hồ Chí Minh.", "Morning check-out, peaceful visit to Truc Lam Monastery, and comfortable return transfer to Ho Chi Minh City.");

        m.put("Ngày 1: TP.HCM - Đà Lạt - Check-in Chặng 1", "Day 1: HCMC - Da Lat - Segment 1 Check-in");
        m.put("Thác Datanla, Quảng trường Lâm Viên", "Datanla Waterfall, Lam Vien Square");
        m.put("Khởi hành đến Đà Lạt, nhận phòng chặng 1 tại Đà Lạt và tham quan thành phố về đêm.", "Transfer to Da Lat, check in for Segment 1, and stroll the evening lakeside.");
        m.put("Ngày 2: Khám Phá Đà Lạt - Làng Hoa & Cao Nguyên", "Day 2: Explore Da Lat - Flower Villages & Highlands");
        m.put("Đỉnh Langbiang, Vườn hoa Thành Phố, Crazy House", "Langbiang Peak, Da Lat Flower Park, Crazy House");
        m.put("Tham quan trọn ngày tại Đà Lạt, tiếp tục nghỉ đêm thứ 2 tại Đà Lạt.", "Full-day sightseeing around Da Lat with a second overnight stay.");
        m.put("Ngày 3: Trả Phòng Đà Lạt - Đèo Khánh Lê - Check-in Nha Trang", "Day 3: Leave Da Lat - Khanh Le Pass - Nha Trang Check-in");
        m.put("Đèo Khánh Lê, Tháp Bà Ponagar, Bãi biển Trần Phú", "Khanh Le Scenic Pass, Po Nagar Cham Towers, Tran Phu Beach");
        m.put("Sáng check-out khách sạn Đà Lạt, di chuyển xuống phố biển Nha Trang nhận phòng chặng 2.", "Morning check-out from Da Lat, descend scenic Khanh Le Pass to Nha Trang, and check in for Segment 2.");
        m.put("Ngày 4: Du Ngoạn Vịnh Nha Trang - Trả Phòng - Kết Thúc", "Day 4: Nha Trang Bay Excursion - Check-out & Departure");
        m.put("Hòn Mun / Vịnh Nha Trang, Chợ Đầm", "Hon Mun Marine Park / Nha Trang Bay, Dam Market");
        m.put("Tham quan vịnh biển Nha Trang, trả phòng trước 12:00 và kết thúc hành trình.", "Cruise Nha Trang Bay, check out before noon, and conclude the tour.");

        m.put("Ngày 1: Đến Phú Quốc - Check-in Resort - Sunset Town", "Day 1: Arrive Phu Quoc - Resort Check-in - Sunset Town");
        m.put("Thị trấn Hoàng Hôn, Cầu Hôn", "Sunset Town, Kiss Bridge");
        m.put("Đón khách tại sân bay Phú Quốc về nhận phòng resort, chiều ngắm hoàng hôn tại Sunset Town.", "Airport pickup to your resort, then catch golden hour at Sunset Town.");
        m.put("Ngày 2: Tour Cano 4 Đảo Nam Phú Quốc - Lặn Ngắm San Hô", "Day 2: 4-Island Speedboat Tour & Coral Snorkeling");
        m.put("Hòn Móng Tay, Hòn Gầm Ghì, Hòn Mây Rút", "Mong Tay Island, Gam Ghi Reef, May Rut Island");
        m.put("Khởi hành cảng An Thới khám phá 4 đảo đẹp nhất phía Nam đảo ngọc.", "Depart An Thoi Harbor for snorkeling and island hopping across southern Phu Quoc.");
        m.put("Ngày 3: Grand World - Trả Phòng - Tiễn Sân Bay", "Day 3: Grand World - Check-out - Airport Drop-off");
        m.put("Grand World, Làng chài Hàm Ninh", "Grand World, Ham Ninh Fishing Village");
        m.put("Thư giãn tại resort, làm thủ tục trả phòng và xe tiễn khách ra sân bay Phú Quốc.", "Leisurely morning at the resort followed by check-out and transfer to PQC Airport.");

        m.put("Ngày 1: Hà Nội – Vịnh Hạ Long – Hang Sửng Sốt – Bãi Cháy", "Day 1: Hanoi - Ha Long Bay - Sung Sot Cave - Bai Chay");
        m.put("Cảng Tuần Châu, Hang Sửng Sốt, Đảo Ti Tốp", "Tuan Chau Pier, Sung Sot Cave, Ti Top Island");
        m.put("Khởi hành từ Hà Nội, lên du thuyền tham quan vịnh di sản, chiều nhận phòng bên bờ vịnh.", "Depart Hanoi, board the cruise through UNESCO karst islands, and check in bayfront by dusk.");
        m.put("Ngày 2: Chèo Kayak – Bảo tàng Quảng Ninh – Hà Nội", "Day 2: Kayaking - Quang Ninh Museum - Hanoi Return");
        m.put("Vịnh Lan Hạ, Chợ hải sản Hạ Long", "Lan Ha Bay, Ha Long Seafood Market");
        m.put("Thư giãn tại khách sạn, dạo biển Bãi Cháy trước khi xe đón về lại Hà Nội.", "Morning relaxation along Bai Chay Beach before shuttle transfer back to Hanoi.");

        m.put("Ngày 1: Hà Nội – Sa Pa – Bản Cát Cát", "Day 1: Hanoi - Sa Pa - Cat Cat Village");
        m.put("Bản Cát Cát, Nhà thờ Đá Sa Pa", "Cat Cat H'Mong Village, Sa Pa Stone Church");
        m.put("Lên đường đến thị trấn sương mù, thăm bản văn hóa người H'Mông và thưởng thức lẩu cá hồi.", "Travel up to misty Sa Pa, visit Cat Cat Village, and enjoy local salmon hotpot.");
        m.put("Ngày 2: Chinh phục Đỉnh Fansipan – Moana View", "Day 2: Conquer Fansipan Summit - Moana Viewpoint");
        m.put("Cáp treo Fansipan, Chùa Bích Vân, Moana", "Fansipan Cable Car, Bich Van Pagoda, Moana Sa Pa");
        m.put("Săn mây trên Nóc nhà Đông Dương, ngắm ruộng bậc thang Mường Hoa từ trên cao.", "Ride the cable car above clouds to the 3,143m summit and Muong Hoa terraced valley.");
        m.put("Ngày 3: Chợ Đêm Sa Pa – Hà Nội", "Day 3: Sa Pa Morning Market - Return to Hanoi");
        m.put("Cầu Kính Rồng Mây, Đèo Ô Quy Hồ", "Rong May Glass Bridge, O Quy Ho Mountain Pass");
        m.put("Ngắm đèo Ô Quy Hồ hùng vĩ trước khi lên xe về Hà Nội.", "Take in views of dramatic O Quy Ho Pass before returning to Hanoi.");

        m.put("Ngày 1: Đà Nẵng – Bán đảo Sơn Trà – Biển Mỹ Khê", "Day 1: Da Nang - Son Tra Peninsula - My Khe Beach");
        m.put("Chùa Linh Ứng, Cầu Rồng, Biển Mỹ Khê", "Linh Ung Pagoda, Dragon Bridge, My Khe Beach");
        m.put("Đón tại sân bay Đà Nẵng, dạo bán đảo Sơn Trà, nhận phòng resort sát biển Mỹ Khê.", "Da Nang Airport pickup, Son Tra coastal drive, and beachfront resort check-in.");
        m.put("Ngày 2: Bà Nà Hills Cầu Vàng – Phố Cổ Hội An", "Day 2: Ba Na Hills Golden Bridge - Hoi An Ancient Town");
        m.put("Cầu Vàng, Làng Pháp, Chùa Cầu Hội An", "Golden Bridge, French Village, Hoi An Japanese Bridge");
        m.put("Tham quan Bà Nà Hills buổi sáng, chiều di chuyển vào Hội An thả đèn hoa đăng sông Hoài.", "Morning at Ba Na Hills, then afternoon transfer to lantern-lit Hoi An along Hoai River.");
        m.put("Ngày 3: Rừng Dừa Bảy Mẫu – Tiễn Sân Bay", "Day 3: Bay Mau Coconut Forest - Airport Drop-off");
        m.put("Rừng dừa Cẩm Thanh, Ngũ Hành Sơn", "Cam Thanh Coconut Forest, Marble Mountains");
        m.put("Trải nghiệm thúng chai Rừng dừa Bảy Mẫu và mua sắm đặc sản trước khi ra sân bay.", "Basket-boat ride through Cam Thanh water palms and souvenir shopping before airport transfer.");

        m.put("Ngày 1: Hà Nội – Cố Đô Hoa Lư – Đỉnh Hang Múa", "Day 1: Hanoi - Hoa Lu Ancient Capital - Hang Mua Peak");
        m.put("Cố đô Hoa Lư, Hang Múa", "Hoa Lu Ancient Temples, Hang Mua Viewpoint");
        m.put("Tham quan đền Vua Đinh – Vua Lê, leo 486 bậc đá Hang Múa ngắm toàn cảnh Tam Cốc.", "Visit King Dinh & King Le temples and climb Hang Mua's 486 stone steps overlooking Tam Coc.");
        m.put("Ngày 2: Quần Thể Danh Thắng Tràng An – Hà Nội", "Day 2: Trang An Grottoes Boat Ride - Hanoi Return");
        m.put("Khu du lịch Tràng An, Chùa Bái Đính", "Trang An Scenic Landscape, Bai Dinh Pagoda");
        m.put("Ngồi thuyền khám phá hệ thống hang động Tràng An kỳ vĩ trước khi xe đưa về Hà Nội.", "Row through limestone caves at Trang An before afternoon limousine return to Hanoi.");
    }

    private static void putTravelPosts(Map<String, String> m) {
        m.put("Cẩm nang du lịch Đà Lạt cho chuyến nghỉ dưỡng ngắn ngày", "Da Lat Travel Guide for a Short Highland Getaway");
        m.put("Gợi ý tổng quan về thời tiết, di chuyển và trải nghiệm phù hợp khi khách tìm nơi lưu trú tại Đà Lạt.", "Overview of Da Lat's cool weather, getting around, and top experiences for your stay.");
        m.put("8 trải nghiệm nên thử khi đến Đà Lạt", "8 Essential Experiences in Da Lat");
        m.put("Các hoạt động nổi bật như khám phá thiên nhiên, thưởng thức cà phê và trải nghiệm khí hậu cao nguyên.", "Nature walks, artisan highland coffee, and pine-valley spots to add to your itinerary.");
        m.put("Cẩm nang du lịch Nha Trang cho kỳ nghỉ biển", "Nha Trang Beach Holiday Travel Guide");
        m.put("Thông tin tổng quan cho khách muốn nghỉ dưỡng biển, tham quan thành phố và chọn resort tại Nha Trang.", "Everything you need for sunny beaches, coastal resorts, and city sights in Nha Trang.");
        m.put("Gợi ý trải nghiệm đảo quanh Nha Trang", "Island-Hopping Ideas Around Nha Trang");
        m.put("Gợi ý các hoạt động biển đảo phù hợp với khách đặt resort hoặc villa ở khu vực Nha Trang.", "Snorkeling, boat excursions, and coastal relaxation for Nha Trang resort guests.");
        m.put("Cẩm nang khám phá phố cổ Hội An", "Hoi An Ancient Town Discovery Guide");
        m.put("Tóm tắt trải nghiệm phố cổ, văn hóa địa phương, ẩm thực và các hoạt động nhẹ nhàng quanh khu lưu trú tại Hội An.", "Lantern streets, heritage architecture, local cuisine, and gentle cycling around Hoi An.");
        m.put("10 hoạt động nên thử ở Hội An", "10 Unforgettable Things to Do in Hoi An");
        m.put("Các hoạt động tham khảo cho khách lưu trú ở Hội An như đi phố cổ, thưởng thức ẩm thực, đạp xe và ghé biển gần đó.", "Heritage walks, street food, countryside bike rides, and An Bang Beach tips.");
        m.put("Cẩm nang du lịch Đà Nẵng cho người mới đi lần đầu", "First-Timer's Travel Guide to Da Nang");
        m.put("Thông tin tổng quan về thành phố biển, khu vực lưu trú, trải nghiệm tham quan và nghỉ dưỡng tại Đà Nẵng.", "Essential neighborhoods, beaches, bridges, and resort districts in Da Nang.");
        m.put("Gợi ý lịch trình 3 ngày tại Đà Nẵng", "Suggested 3-Day Da Nang Itinerary");
        m.put("Lịch trình tham khảo giúp khách sắp xếp thời gian giữa nghỉ dưỡng, ăn uống và tham quan khi lưu trú ở Đà Nẵng.", "A balanced 3-day schedule mixing beaches, local food, and day excursions.");
        m.put("Cẩm nang du lịch Sa Pa", "Sa Pa Mountain Travel Guide");
        m.put("Gợi ý tổng quan về khí hậu vùng núi, ruộng bậc thang, trekking và các trải nghiệm phù hợp tại Sa Pa.", "Mountain climate tips, terraced valleys, trekking trails, and ethnic villages in Sa Pa.");
        m.put("Sa Pa cho du khách yêu du lịch bền vững", "Sa Pa for Sustainable Travelers");
        m.put("Gợi ý trekking, homestay và trải nghiệm địa phương phù hợp với khách tìm nơi lưu trú tại Sa Pa.", "Eco-friendly treks, homestay stays, and community experiences in Sa Pa.");
        m.put("Cẩm nang du lịch Phú Quốc", "Phu Quoc Island Travel Guide");
        m.put("Thông tin tổng quan cho khách muốn nghỉ dưỡng biển đảo, chọn resort và khám phá thiên nhiên tại Phú Quốc.", "Island beaches, sunset coasts, resorts, and national park highlights.");
        m.put("Gợi ý lịch trình Phú Quốc 3 ngày 2 đêm", "3-Day 2-Night Phu Quoc Island Itinerary");
        m.put("Lịch trình tham khảo cho khách muốn kết hợp nghỉ dưỡng, tham quan và trải nghiệm đảo trong chuyến đi ngắn ngày.", "Curated 3D2N itinerary combining island cruises, sunset spots, and resort downtime.");
        m.put("Cẩm nang du lịch Hà Nội cho chuyến đi đầu tiên", "Hanoi First-Visit Travel Guide");
        m.put("Gợi ý tổng quan về phố cổ, ẩm thực, di chuyển và các khu vực phù hợp khi khách tìm nơi lưu trú tại Hà Nội.", "Old Quarter charm, street food, getting around, and best stay areas in Hanoi.");
        m.put("Cẩm nang du lịch Ninh Bình", "Ninh Binh Travel Guide");
        m.put("Tóm tắt trải nghiệm Tràng An, Tam Cốc, Hang Múa và các điểm tham quan núi đá vôi gần khu lưu trú.", "Trang An boat rides, Tam Coc rivers, Hang Mua peaks, and karst valleys.");
        m.put("Cẩm nang du lịch Hà Giang", "Ha Giang Mountain Loop Guide");
        m.put("Gợi ý cung đường, mùa đi đẹp và những trải nghiệm nổi bật khi khách tìm nơi lưu trú hoặc gợi ý tại Hà Giang.", "Best seasons, mountain passes, and local culture along the Ha Giang loop.");
        m.put("Gợi ý khám phá TP. Hồ Chí Minh", "Ho Chi Minh City Explorer Guide");
        m.put("Tóm tắt các trải nghiệm đô thị, ẩm thực, mua sắm và tham quan khi người dùng nhập TP.HCM, HCM, Sài Gòn hoặc Hồ Chí Minh.", "Urban landmarks, coffee culture, nightlife, and dining across Ho Chi Minh City.");
        m.put("Cẩm nang Quảng Ninh và vịnh Hạ Long", "Quang Ninh & Ha Long Bay Guide");
        m.put("Gợi ý tham quan Hạ Long, trải nghiệm biển đảo và lịch trình phù hợp khi khách tìm Quảng Ninh hoặc Hạ Long.", "Cruises, limestone bays, and coastal stays across Ha Long and Quang Ninh.");
        m.put("Hồ Thác Bà và gợi ý du lịch Yên Bái", "Thac Ba Lake & Yen Bai Travel Ideas");
        m.put("Gợi ý một điểm đến thiên nhiên tại Yên Bái, phù hợp khi khách tìm yen bai hoặc yenbai.", "Scenic terraces and emerald lakeside retreats in Yen Bai.");
        m.put("Mộc Châu - điểm đến thiên nhiên tại Sơn La", "Moc Chau Highland Escape in Son La");
        m.put("Gợi ý cao nguyên Mộc Châu, khí hậu mát mẻ và các trải nghiệm xanh khi khách tìm Sơn La hoặc sonla.", "Rolling tea plantations, cool mountain air, and waterfalls in Moc Chau.");
        m.put("Lào Cai và hành trình lên Sa Pa", "Lao Cai & the Gateway Journey to Sa Pa");
        m.put("Gợi ý cách nhìn Lào Cai như cửa ngõ đến Sa Pa, phù hợp cho các keyword lao cai, Lào Cai, Sa Pa và sapa.", "How Lao Cai connects borderlands, valleys, and mountain journeys to Sa Pa.");
        m.put("Khám phá Vũng Tàu trong 2 ngày 1 đêm", "2D1N Coastal Escape to Vung Tau");
        m.put("Gợi ý lịch trình cuối tuần đến thành phố biển gần Sài Gòn nhất, kết hợp nghỉ dưỡng và hải sản.", "Weekend beach itinerary near Ho Chi Minh City with coastal walks and seafood.");
        m.put("Trải nghiệm chợ nổi Cái Răng — Cần Thơ", "Cai Rang Floating Market Experience - Can Tho");
        m.put("Hướng dẫn khám phá chợ nổi nổi tiếng và ẩm thực đặc trưng miền Tây sông nước.", "Early-morning river boats, tropical orchards, and Mekong Delta culinary stops.");
        m.put("Mũi Né — thiên đường kite surf và đồi cát", "Mui Ne: Kitesurfing & Sand Dunes");
        m.put("Điểm đến biển nổi tiếng cho thể thao nước và kỳ nghỉ biển khác biệt.", "Windy beachfront resorts, red & white dunes, and watersports.");
        m.put("Sài Gòn về đêm — lịch trình ăn uống và khám phá", "Ho Chi Minh City Nightlife & Food Trail");
        m.put("Những điểm ăn ngon và vui chơi về đêm tại thành phố năng động nhất Việt Nam.", "Evening street food, walking streets, and rooftop views across Saigon.");
        m.put("Khám phá Fansipan khi đến Sa Pa", "Reaching Mount Fansipan from Sa Pa");
        m.put("Gợi ý trải nghiệm Fansipan cho khách muốn thêm hoạt động nổi bật vào chuyến đi Sa Pa.", "Cable car rides and cloud-sea vistas atop Indochina's highest summit.");
    }

    private static void putAccommodations(Map<String, String> m) {
        m.put("Khách sạn hiện đại nằm ngay trung tâm thành phố Đà Lạt, cách chợ đêm Đà Lạt 500m. Phòng rộng rãi, view đẹp, tiện nghi đầy đủ.", "Modern hotel in central Da Lat, just 500m from the Night Market, with spacious rooms and full amenities.");
        m.put("Khách sạn 3 sao thiết kế phong cách Châu Âu, gần hồ Xuân Hương và Vườn hoa thành phố. Dịch vụ tận tình, giá cả phải chăng.", "European-inspired 3-star hotel near Xuan Huong Lake and City Flower Garden with attentive service.");
        m.put("Khách sạn 5 sao sang trọng bậc nhất Đà Lạt, tọa lạc trên đồi thông với tầm nhìn toàn cảnh thung lũng. Spa cao cấp, nhà hàng fine dining, hồ bơi vô cực.", "Luxury 5-star pine-hill sanctuary in Da Lat featuring panoramic valley views, spa, fine dining, and infinity pool.");
        m.put("Biệt thự nghỉ dưỡng phong cách Đông Dương sang trọng tọa lạc ngay trên bãi biển riêng Cam Ranh. Hồ bơi private, butler riêng, view biển vô cực.", "Indochine luxury beachfront villas on private Cam Ranh shores with private pools and dedicated butler service.");
        m.put("Villa bungalow giữa rừng nguyên sinh núi Bà Nà, thiết kế gỗ tự nhiên ấm áp. Gần cáp treo dài nhất thế giới, khí hậu mát mẻ quanh năm.", "Warm timber bungalows nestled in Ba Na's mountain forest near the cable car, enjoying cool air year-round.");
        m.put("Nhà dân truyền thống 3 gian mái ngói ven sông Thu Bồn, phố cổ Hội An chỉ 5 phút đi bộ. Bữa sáng bánh mì Hội An tự làm, xe đạp miễn phí.", "Traditional tiled riverside homestay on Thu Bon River, a 5-minute walk to Hoi An Ancient Town with free bicycles.");
        m.put("Căn nhà gỗ thông Đà Lạt phong cách Pháp cổ giữa vườn hoa dã quỳ. Lò sưởi củi, bếp nấu chung, view đồi thông yên tĩnh tuyệt đối.", "Classic French-style pinewood cabin surrounded by wild sunflowers, complete with fireplace and peaceful hillside views.");
        m.put("Khu nghỉ dưỡng 5 sao trên đảo Hòn Tre huyền thoại, kết nối bằng cáp treo vượt biển dài nhất thế giới. Công viên nước, sân golf, casino, spa đẳng cấp quốc tế.", "5-star island resort on Hon Tre Island featuring a water park, golf course, private beaches, and luxury spa.");
        m.put("Khu nghỉ dưỡng 5 sao hướng biển Mỹ Khê nổi tiếng. Hồ bơi nước ngọt + muối, nhà hàng fine dining, spa phong cách Á Đông, bãi biển riêng 200m.", "5-star resort along famed My Khe Beach offering freshwater & saltwater lagoons, Asian-inspired spa, and private beach.");
        m.put("Khách sạn 5 sao quốc tế tọa lạc ngay trung tâm bãi biển Trần Phú, view biển toàn cảnh.", "International 5-star hotel overlooking Tran Phu Beach with sweeping ocean vistas.");
        m.put("Khách sạn 4 sao hiện đại tọa lạc bên sông Hàn, cách bãi biển Mỹ Khê 5 phút.", "Modern 4-star riverside hotel along the Han River, 5 minutes from My Khe Beach.");
        m.put("Khách sạn boutique 4 sao phong cách Đông Dương nằm sát phố cổ, cách Chùa Cầu 300m.", "4-star Indochine boutique hotel right beside Hoi An Ancient Town, 300m from the Japanese Covered Bridge.");
        m.put("Khách sạn lịch sử 5 sao nằm tại trung tâm quận Hoàn Kiếm, kiến trúc Pháp cổ điển.", "Historic 5-star French-colonial landmark in central Hoan Kiem District, Hanoi.");
        m.put("Khách sạn boutique hướng thung lũng Mường Hoa, phù hợp nghỉ dưỡng và săn mây.", "Boutique hotel overlooking Muong Hoa Valley, tailored for cloud hunting and mountain retreats.");
        m.put("Resort ven biển phía tây đảo Phú Quốc, có hồ bơi ngoài trời và nhà hàng hải sản.", "West-coast Phu Quoc beachfront resort featuring sunset pools and fresh seafood dining.");
        m.put("Villa riêng giữa đồi thông Đà Lạt, có bếp, sân BBQ và phòng khách rộng cho nhóm gia đình.", "Private villa tucked among Da Lat's pine hills with full kitchen, BBQ courtyard, and family lounge.");
        m.put("Villa biển phía tây Phú Quốc, thích hợp nhóm bạn và gia đình muốn nghỉ dưỡng riêng tư.", "West-coast beachfront villa ideal for families and groups seeking private island relaxation.");
        m.put("Homestay gần bến Tam Cốc, view núi đá vôi, có xe đạp miễn phí và bữa sáng địa phương.", "Karst-view homestay near Tam Coc boat pier offering complimentary bikes and local breakfast.");
        m.put("Homestay bản làng nhìn ra thung lũng Mường Hoa, phù hợp du khách thích trekking và trải nghiệm địa phương.", "Hill-tribe village homestay overlooking Muong Hoa Valley for trekking and local immersion.");
        m.put("Resort nghỉ dưỡng bên vịnh Hạ Long, phù hợp khách tìm Quảng Ninh hoặc Hạ Long.", "Scenic bayfront resort along Ha Long Bay in Quang Ninh.");
        m.put("Khách sạn 5 sao biểu tượng tại trung tâm Quận 1, gần chợ Bến Thành và các địa điểm lịch sử.", "Iconic 5-star hotel in central District 1 near Ben Thanh Market and historic landmarks.");
        m.put("Khách sạn 5 sao đẳng cấp nằm ngay bờ biển Vũng Tàu, view biển toàn cảnh.", "Upscale 5-star beachfront hotel in Vung Tau with panoramic ocean views.");
        m.put("Khu nghỉ dưỡng 5 sao bên sông Hậu, kiến trúc địa phương kết hợp hiện đại, trải nghiệm sông nước miền Tây.", "5-star Mekong riverside sanctuary blending regional heritage architecture and river culture.");
        m.put("Resort biển phong cách làng chài, nằm trên bãi biển Mũi Né với hồ bơi vô cực và đồi cát gần kề.", "Fishing-village inspired resort directly on Mui Ne Beach with infinity pool near the dunes.");
        m.put("Khách sạn trung tâm thành phố Lào Cai, thuận tiện đi Sa Pa, cửa khẩu quốc tế và chợ Cốc Lếu.", "Central Lao Cai hotel with easy access to Sa Pa transfers and Coc Leu Market.");
        m.put("Homestay gần chợ phiên Bắc Hà, nhà sàn gỗ, bếp lửa chung và trải nghiệm ẩm thực địa phương.", "Wooden stilt-house homestay near Bac Ha Sunday Market with local hearth dining.");
        m.put("Khách sạn nhỏ tại phố cổ Đồng Văn, phù hợp khách đi cung Hà Giang loop và nghỉ qua đêm sau chặng đèo.", "Cozy hotel in Dong Van Old Quarter designed for Ha Giang Loop travelers.");
        m.put("Homestay nhìn hẻm Tu Sản và dòng Nho Quế, có sân hiên ngắm bình minh trên đèo Mã Pì Lèng.", "Homestay perched above Tu San Canyon and Nho Que River with sunrise terrace on Ma Pi Leng Pass.");
        m.put("Khu nghỉ nhà gỗ giữa ruộng bậc thang, phù hợp mùa lúa chín và các chuyến trekking nhẹ.", "Timber eco-lodge nestled within golden rice terraces, ideal for gentle treks.");
        m.put("Resort khoáng nóng ở thung lũng Tú Lệ, có bể ngâm ngoài trời và nhà hàng đặc sản Tây Bắc.", "Natural hot-spring resort in Tu Le Valley with outdoor mineral baths and Northwest cuisine.");
        m.put("Khách sạn cạnh đồi chè Mộc Châu, thuận tiện đi thác Dải Yếm, rừng thông Bản Áng và trang trại bò sữa.", "Hotel beside Moc Chau's lush tea hills near Dai Yem Waterfall and Ban Ang Pine Forest.");
        m.put("Farmstay có vườn dâu, khu BBQ và xe đạp miễn phí, phù hợp gia đình có trẻ nhỏ.", "Family-friendly farmstay with strawberry gardens, BBQ courtyard, and complimentary bicycles.");
        m.put("Villa ven sông gần khu danh thắng Tràng An, có bếp riêng, sân vườn và không gian yên tĩnh cho gia đình.", "Tranquil riverside villa near Trang An Scenic Complex featuring private kitchen and garden.");
        m.put("Khách sạn gần bến du thuyền Hạ Long, thuận tiện đi tour vịnh và khu vui chơi Bãi Cháy.", "Hotel near Ha Long cruise marina and Bai Chay entertainment hub.");
        m.put("Homestay sát biển Bãi Sau, có bếp chung, sân thượng và phòng gia đình cho chuyến đi cuối tuần.", "Beachfront Back Beach homestay with shared kitchen, rooftop terrace, and family rooms.");
        m.put("Homestay ven sông gần chợ nổi Cái Răng, có thuyền nhỏ, bữa sáng miền Tây và vườn cây ăn trái.", "Riverside homestay near Cai Rang Floating Market with boat tours and tropical orchard breakfast.");
        m.put("Khách sạn gần Grand World và VinWonders, phù hợp gia đình muốn kết hợp vui chơi và nghỉ biển.", "Hotel near Grand World and VinWonders Phu Quoc, ideal for family theme-park and beach trips.");
        m.put("Villa gần đồi cát bay Mũi Né, có bếp riêng, hồ bơi nhỏ và sân BBQ cho nhóm bạn.", "Private villa near Mui Ne Flying Sand Dunes with plunge pool, full kitchen, and BBQ area.");
        m.put("Khu nghỉ dưỡng biệt thự Pháp cổ giữa rừng thông Đà Lạt, có spa, hồ bơi nước ấm và nhà hàng sân vườn.", "Heritage French-colonial villas set in Da Lat pine forests with heated pool, spa, and garden dining.");
        m.put("Resort ven hồ Tuyền Lâm với không gian rộng, phù hợp gia đình nghỉ dưỡng và hội nhóm công ty.", "Spacious lakeside resort on Tuyen Lam Lake for family retreats and group getaways.");
        m.put("Resort phong cách châu Âu trên đồi thông, có sân golf, hồ bơi trong nhà và khu nhà hàng nhìn thung lũng.", "European-style pine-hill resort offering a golf course, heated indoor pool, and valley-view dining.");
        m.put("Homestay gần đồi chè Cầu Đất, có khu vườn rau, bếp chung và trải nghiệm săn mây buổi sáng.", "Countryside homestay near Cau Dat Tea Hill with organic garden and morning cloud hunting.");
        m.put("Homestay nhỏ bên hồ Tuyền Lâm, có sân vườn, bếp chung và dịch vụ thuê xe máy đi các điểm gần hồ.", "Intimate garden homestay beside Tuyen Lam Lake with shared kitchen and scooter rental.");
        m.put("Villa riêng trong thung lũng hoa oải hương, có sân BBQ, bếp riêng và phòng khách rộng.", "Private villa in Lavender Valley featuring BBQ lawn, kitchen, and spacious lounge.");
        m.put("Villa ven hồ Tuyền Lâm dành cho nhóm bạn và gia đình, có hồ bơi riêng, bếp và sân ngắm hoàng hôn.", "Lakeside villa on Tuyen Lam Lake for groups and families with private pool and sunset deck.");
        m.put("Khách sạn MyHome DiAn Hotel tọa lạc tại 35 đường số 3, khu phố Thống Nhất 1, Dĩ An, Hồ Chí Minh — thuận tiện di chuyển và demo dẫn đường AR.", "MyHome DiAn Hotel located in Di An, Binh Duong with convenient transit access and AR navigation support.");
        m.put("Khách sạn KoChi Hotel tại Đ. Lương Định Của, hỗ trợ kiểm thử dẫn đường AR thực địa.", "KoChi Hotel on Luong Dinh Cua St., supporting real-world AR walking navigation.");
    }

    private static void putRooms(Map<String, String> m) {
        // Common Vietnamese Room Names
        m.put("Phòng Tiêu Chuẩn Giường King", "Standard King Room");
        m.put("Phòng Deluxe Giường Đôi", "Deluxe Twin Room");
        m.put("Phòng Gia Đình", "Family Room");
        m.put("Phòng Suite Cao Cấp", "Executive Suite");
        m.put("Phòng Hai Giường Đơn Tiêu Chuẩn", "Standard Twin Room");
        m.put("Phòng Superior Giường Đôi", "Superior Double Room");
        m.put("Phòng Gia Đình Rộng", "Spacious Family Room");
        m.put("Phòng VIP Panorama", "VIP Panorama Room");
        m.put("Phòng Truyền Thống", "Traditional Heritage Room");
        m.put("Phòng Deluxe Riêng", "Private Deluxe Room");
        m.put("Phòng Gia Đình Ven Sông", "Riverside Family Room");
        m.put("Phòng Nhà Gỗ Tiêu Chuẩn", "Standard Pinewood Room");
        m.put("Phòng Áp Mái View Đồi", "Attic Pine-Hill View Room");
        m.put("Phòng Gia Đình Vườn Hoa", "Flower Garden Family Room");
        m.put("Phòng Vườn Tiêu Chuẩn", "Standard Garden Room");
        m.put("Phòng Gia Đình Tam Cốc", "Tam Coc Family Room");
        m.put("Phòng Gỗ View Núi", "Timber Mountain-View Room");
        m.put("Phòng Gỗ Na Hối", "Na Hoi Timber Room");
        m.put("Nhà Gia Đình Bắc Hà", "Bac Ha Family House");
        m.put("Phòng Núi Tiêu Chuẩn", "Standard Mountain Room");
        m.put("Bungalow Ruộng Bậc Thang", "Rice Terrace Bungalow");
        m.put("Phòng Biển Tiêu Chuẩn", "Standard Beach Room");
        m.put("Phòng Ven Sông", "Riverside Room");
        m.put("Phòng Vườn Cầu Đất", "Cau Dat Garden Room");
        m.put("Phòng Hồ Tiêu Chuẩn", "Standard Lake Room");
        m.put("Phòng Tiêu Chuẩn MyHome", "MyHome Standard Room");
        m.put("Phòng Tiêu Chuẩn Giường Đôi KoChi", "KoChi Standard King Room");

        // Bed types
        m.put("1 giường cỡ King", "1 King bed");
        m.put("1 giường King size", "1 King bed");
        m.put("1 giường King cỡ lớn", "1 Large King bed");
        m.put("1 giường King", "1 King bed");
        m.put("2 giường King size", "2 King beds");
        m.put("2 giường King", "2 King beds");
        m.put("3 giường King", "3 King beds");
        m.put("1 giường Queen", "1 Queen bed");
        m.put("2 giường Queen", "2 Queen beds");
        m.put("3 giường Queen", "3 Queen beds");
        m.put("1 Giường Đôi Queen", "1 Queen Bed");
        m.put("1 giường đôi", "1 Double bed");
        m.put("2 giường đôi", "2 Double beds");
        m.put("2 giường đơn", "2 Single beds");
        m.put("1 giường King + 1 giường đơn", "1 King bed + 1 Single bed");
        m.put("1 giường King + 1 đơn", "1 King bed + 1 Single bed");
        m.put("1 giường đôi + 2 giường đơn", "1 Double bed + 2 Single beds");
        m.put("1 giường King hoặc 2 giường đơn", "1 King bed or 2 Single beds");
        m.put("1 giường King + sofa bed", "1 King bed + sofa bed");

        // Specific room descriptions
        m.put("Phòng tiêu chuẩn 25m², tầm nhìn thành phố, WiFi miễn phí, điều hoà, minibar.", "25m² Standard room with city view, free Wi-Fi, air conditioning, and minibar.");
        m.put("Phòng Deluxe 30m² với ban công riêng, view vườn hoa. Bao gồm bữa sáng.", "30m² Deluxe room with private balcony overlooking the flower garden. Breakfast included.");
        m.put("Phòng gia đình 40m², phù hợp gia đình có trẻ nhỏ. Có bồn tắm lớn.", "40m² Family room ideal for families with children, featuring a spacious soaking tub.");
        m.put("Suite 55m² sang trọng với phòng khách riêng, view hồ Xuân Hương, bồn tắm jacuzzi.", "55m² Luxury suite featuring a separate living room, Xuan Huong Lake view, and jacuzzi tub.");
        m.put("Phòng standard 22m², nội thất đơn giản tiện nghi, WiFi miễn phí.", "22m² Standard room with practical furnishings and complimentary high-speed Wi-Fi.");
        m.put("Phòng Superior 28m² với view đồi thông, bao gồm bữa sáng buffet.", "28m² Superior room overlooking pine hills with daily buffet breakfast included.");
        m.put("Phòng gia đình rộng 45m², lý tưởng cho nhóm bạn hoặc gia đình lớn.", "Spacious 45m² family room ideal for groups or larger families.");
        m.put("Phòng VIP 50m² với ban công rộng, view 360° toàn cảnh Đà Lạt.", "50m² VIP room featuring a wide balcony with 360° panoramic views of Da Lat.");
        m.put("Phòng Deluxe 35m², view vườn thông tĩnh lặng, bồn tắm đứng + bồn ngâm riêng.", "35m² Deluxe room overlooking quiet pine gardens with walk-in shower and private soaking tub.");
        m.put("Phòng Premium 42m², tầm nhìn thung lũng ngoạn mục, minibar complimentary.", "42m² Premium room with sweeping valley vistas and complimentary minibar.");
        m.put("Suite gia đình 65m², 2 phòng ngủ, phòng khách, bếp nhỏ, phù hợp nghỉ dưỡng dài ngày.", "65m² Two-bedroom family suite with lounge and kitchenette, ideal for extended stays.");
        m.put("Suite Tổng Thống 100m², sang trọng nhất khách sạn. Phòng khách riêng, bàn làm việc, spa tại phòng, butler riêng.", "100m² Presidential Suite with private parlor, executive desk, in-room spa, and dedicated butler.");
        m.put("Biệt thự 80m² có hồ bơi riêng, vườn nhiệt đới, view núi. Bao gồm bữa sáng đặt tại phòng.", "80m² Private-pool villa amidst tropical gardens and mountain views. In-villa breakfast included.");
        m.put("Biệt thự 120m² sát biển, hồ bơi private infinity tràn ra biển. Butler phục vụ 24/7.", "120m² Beachfront villa featuring a private infinity pool and 24/7 butler service.");
        m.put("Biệt thự 200m² hai tầng, 3 phòng ngủ, phòng khách rộng, bếp ăn full, hồ bơi private.", "200m² Two-story, 3-bedroom villa with full kitchen, living room, and private pool.");
        m.put("Bungalow 60m² gỗ tự nhiên, sàn kính ngắm rừng, bồn tắm thảo mộc, hơi sương sáng sớm.", "60m² Natural-timber bungalow with forest glass floor panels and herbal soaking tub.");
        m.put("Cabin 45m² dành cho nhóm bạn, view đồi thông, sân hiên ngoài trời có bếp nướng BBQ.", "45m² Pine-hill cabin with outdoor terrace and BBQ grill for groups.");
        m.put("Suite trên cây 70m², ban công 360° nhìn toàn rừng, bồn tắm jacuzzi ngoài trời.", "70m² Treetop suite boasting a 360° forest balcony and outdoor jacuzzi.");
        m.put("Phòng 20m² trang trí bằng đồ gốm Chu Đậu và tranh lụa Hội An. Nhà tắm chung sạch sẽ.", "20m² Room decorated with Chu Dau ceramics and Hoi An silk paintings (clean shared bath).");
        m.put("Phòng 25m² nhà tắm riêng, cửa sổ nhìn vườn, bao gồm bữa sáng phở và bánh mì.", "25m² Private-bath garden room including homemade pho and banh mi breakfast.");
        m.put("Phòng 35m² ban công nhìn sông Thu Bồn, lý tưởng cho gia đình nhỏ có trẻ em.", "35m² Family room with Thu Bon River balcony, well suited for families with young children.");
        m.put("Phòng gỗ thông 22m², lò sưởi mini, nội thất vintage, bao gồm bữa sáng bánh mì thịt nướng.", "22m² Pinewood room with mini fireplace, vintage decor, and hot breakfast included.");
        m.put("Phòng áp mái 28m² cửa sổ mái kính, view đồi thông xanh, đặc biệt yên tĩnh.", "28m² Skylight attic room with tranquil pine-hill views.");
        m.put("Phòng 38m² sân thượng riêng nhìn ra vườn hoa dã quỳ, thích hợp gia đình hoặc nhóm nhỏ.", "38m² Room with private rooftop deck overlooking wild sunflower gardens.");
        m.put("Phòng Deluxe 42m² view biển, bao gồm vé cáp treo và công viên giải trí Vinpearl Land.", "42m² Ocean-view Deluxe room including cable car and theme park passes.");
        m.put("Suite 65m² ban công hướng biển, bồn tắm jacuzzi trong phòng, dịch vụ butler cao cấp.", "65m² Oceanfront suite featuring private balcony, in-room jacuzzi, and butler service.");
        m.put("Villa riêng 150m² với hồ bơi private, 2 phòng ngủ, bếp ăn, phù hợp gia đình hoặc tuần trăng mật.", "150m² Two-bedroom private-pool villa with kitchen, ideal for families or honeymoons.");
        m.put("Phòng 40m² view vườn nhiệt đới, bao gồm bữa sáng buffet tại nhà hàng La Maison 1888.", "40m² Tropical garden room with daily buffet breakfast included.");
        m.put("Phòng 48m² view biển Mỹ Khê, bãi tắm riêng 200m, ghế nằm và ô dù phục vụ tận nơi.", "48m² Room overlooking My Khe Beach with 200m private shore and beachside lounger service.");
        m.put("Suite gia đình 80m², 2 phòng ngủ, phòng khách riêng, view biển panorama, bếp nhỏ.", "80m² Two-bedroom family suite featuring ocean views, living area, and kitchenette.");
        m.put("Phòng 32m² hướng thành phố, tiện nghi chuẩn 5 sao.", "32m² City-view room equipped with full 5-star amenities.");
        m.put("Phòng 42m² hướng biển, ban công riêng ngắm bình minh trên vịnh Nha Trang.", "42m² Oceanfront room with private balcony for Nha Trang Bay sunrises.");
        m.put("Suite 65m² hướng biển, phòng khách riêng, bồn tắm jacuzzi.", "65m² Ocean-view suite featuring separate lounge and jacuzzi bathtub.");
        m.put("Phòng 28m² hướng sông Hàn, view cầu Rồng lung linh về đêm.", "28m² Han River room overlooking Dragon Bridge illuminated at night.");
        m.put("Phòng 35m², tầng cao, bao gồm bữa sáng buffet.", "35m² High-floor room with buffet breakfast included.");
        m.put("Hai phòng liên thông 50m², phù hợp gia đình.", "50m² Interconnecting twin rooms tailored for families.");
        m.put("Phòng 26m² thiết kế truyền thống, gần phố cổ.", "26m² Classic-inspired room steps away from Hoi An Ancient Town.");
        m.put("Phòng 33m² tầng trệt, lối ra hồ bơi trực tiếp.", "33m² Ground-floor room offering direct swim-up pool access.");
        m.put("Suite 55m² phong cách cổ điển, phòng khách riêng.", "55m² Heritage-style suite with private sitting lounge.");
        m.put("Phòng 32m² khu Historical Wing, nội thất gỗ cổ điển.", "32m² Historical Wing room finished with classic hardwood interiors.");
        m.put("Suite 75m² khu Opera Wing, phòng khách riêng, butler 24/7.", "75m² Opera Wing prestige suite with separate lounge and 24/7 butler.");
        m.put("Phòng gia đình 52m², hai phòng ngủ, view Hồ Hoàn Kiếm.", "52m² Two-bedroom family room overlooking Hoan Kiem Lake.");
        m.put("Phòng 24m² có cửa sổ nhìn thị trấn Sa Pa.", "24m² Room with town views over misty Sa Pa.");
        m.put("Phòng 32m² có ban công nhìn thung lũng, bao gồm bữa sáng.", "32m² Valley-balcony room with breakfast included.");
        m.put("Phòng 38m² hướng vườn nhiệt đới, bao gồm bữa sáng buffet.", "38m² Tropical garden room with daily buffet breakfast.");
        m.put("Suite 58m² hướng biển, ban công riêng ngắm hoàng hôn.", "58m² Oceanfront suite featuring a private sunset balcony.");
        m.put("Căn villa 2 phòng ngủ nhìn ra đồi thông, phù hợp gia đình nhỏ.", "Two-bedroom villa facing pine hills, ideal for small families.");
        m.put("Căn villa sân vườn, bếp riêng và khu BBQ ngoài trời.", "Garden villa with private kitchen and outdoor BBQ terrace.");
        m.put("Villa hai phòng ngủ gần biển, có ban công ngắm hoàng hôn.", "Two-bedroom beachfront villa featuring a sunset balcony.");
        m.put("Villa hồ bơi riêng cho nhóm lớn, có bếp và phòng khách.", "Private-pool villa for larger groups with kitchen and spacious living room.");
        m.put("Phòng riêng nhìn ra vườn, phù hợp khách đi cặp đôi.", "Private garden-view room tailored for couples.");
        m.put("Phòng gia đình rộng, có ban công nhìn núi đá vôi.", "Spacious family room with private balcony overlooking limestone mountains.");
        m.put("Phòng gỗ đơn giản, có cửa sổ nhìn ruộng bậc thang.", "Cozy timber room with window views of rice terraces.");
        m.put("Phòng có ban công riêng, bao gồm bữa sáng địa phương.", "Private-balcony room including homemade local breakfast.");
        m.put("Phòng hướng vịnh, ban công riêng và bữa sáng buffet.", "Bay-view room with private balcony and buffet breakfast.");
        m.put("Suite tầng cao nhìn toàn cảnh vịnh Hạ Long, có phòng khách riêng.", "High-floor suite with panoramic Ha Long Bay views and separate lounge.");
        m.put("Phòng 34m², view thành phố, bao gồm bữa sáng.", "34m² City-view room with breakfast included.");
        m.put("Phòng 42m² góc nhìn toàn cảnh Quận 1 và sông Sài Gòn.", "42m² Corner room overlooking District 1 and Saigon River.");
        m.put("Phòng 32m² hướng biển, ban công ngắm hoàng hôn Vũng Tàu.", "32m² Ocean-view room with private sunset balcony in Vung Tau.");
        m.put("Phòng 40m² nhìn ra hồ bơi tràn bờ và biển, bao gồm bữa sáng.", "40m² Room overlooking infinity pool and ocean with breakfast included.");
        m.put("Phòng 42m² hướng sông Hậu, bao gồm bữa sáng và kayak miễn phí.", "42m² Hau River room with breakfast and complimentary kayaks.");
        m.put("Suite riêng với hồ bơi nhỏ, view sông tuyệt đẹp.", "Private suite featuring a plunge pool and serene river vistas.");
        m.put("Phòng bungalow nhìn ra biển, có bếp nhỏ và ban công riêng.", "Sea-view bungalow with kitchenette and private balcony.");
        m.put("Villa vườn, 2 phòng ngủ, phù hợp gia đình và nhóm bạn 4 người.", "Two-bedroom garden villa suited for families and groups of 4.");
        m.put("Phòng 26m² hướng phố, phù hợp khách công tác hoặc nghỉ ngắn ngày.", "26m² City room designed for business travelers and short stays.");
        m.put("Phòng 34m² hướng sông Hồng, có bàn làm việc và bữa sáng.", "34m² Red River room with work desk and breakfast included.");
        m.put("Hai phòng liên thông cho gia đình, có minibar và phòng tắm riêng.", "Connecting family rooms with minibar and private bathrooms.");
        m.put("Phòng gỗ ấm cúng, cửa sổ nhìn vườn mận và bản làng.", "Warm timber room overlooking plum orchards and highland village.");
        m.put("Phòng có ban công nhìn thung lũng, bao gồm bữa sáng địa phương.", "Valley-balcony room with local breakfast included.");
        m.put("Phòng gia đình rộng, có khu sinh hoạt chung và ấm đun nước.", "Spacious family room with shared lounge and electric kettle.");
        m.put("Phòng tiêu chuẩn tường đá, có máy lạnh, nước nóng và WiFi.", "Stone-walled standard room with A/C, hot water, and Wi-Fi.");
        m.put("Phòng tầng cao nhìn phố cổ Đồng Văn, có ban công nhỏ.", "Upper-floor room with small balcony overlooking Dong Van Old Quarter.");
        m.put("Suite rộng cho nhóm nhỏ, nhìn núi đá và phố cổ về đêm.", "Spacious suite overlooking karst peaks and evening Old Quarter lights.");
        m.put("Phòng riêng đơn giản, cửa sổ nhìn núi đá và thung lũng.", "Simple private room framing limestone peaks and valley scenery.");
        m.put("Phòng có ban công riêng nhìn sông Nho Quế từ xa.", "Private-balcony room with distant views over Nho Que River.");
        m.put("Phòng gia đình có khu ngồi chung và bữa sáng địa phương.", "Family room featuring shared lounge and local breakfast.");
        m.put("Bungalow gỗ riêng, có ban công nhìn ruộng bậc thang.", "Private timber bungalow with terrace-view balcony.");
        m.put("Phòng rộng hơn, ban công riêng và bữa sáng bản địa.", "Larger deluxe room with private balcony and local breakfast.");
        m.put("Phòng gia đình có sân hiên, phù hợp nhóm săn mùa lúa chín.", "Family terrace room tailored for harvest-season travelers.");
        m.put("Phòng gần khu khoáng nóng, có ban công nhìn thung lũng.", "Valley-balcony room near natural mineral hot springs.");
        m.put("Suite riêng có bồn ngâm trong phòng và phòng khách nhỏ.", "Private suite featuring an in-room soaking tub and parlor.");
        m.put("Phòng gia đình rộng, gần khu hồ bơi và nhà hàng.", "Spacious family room steps from the pool and restaurant.");
        m.put("Phòng gọn gàng, cửa sổ nhìn đồi chè và khu vườn.", "Cozy room overlooking tea plantations and gardens.");
        m.put("Phòng có ban công, bàn làm việc và bữa sáng.", "Balcony room with work desk and breakfast included.");
        m.put("Phòng gia đình rộng, phù hợp nhóm đi Mộc Châu cuối tuần.", "Spacious family room ideal for weekend Moc Chau trips.");
        m.put("Phòng nhìn vườn, có lối ra sân chung và bếp nhỏ.", "Garden-view room with courtyard access and kitchenette.");
        m.put("Phòng có ban công nhìn đồi chè, phù hợp cặp đôi.", "Tea-hill balcony room ideal for couples.");
        m.put("Phòng có ban công nhìn vườn dâu, bao gồm bữa sáng.", "Strawberry-garden balcony room with breakfast included.");
        m.put("Phòng gia đình có khu sinh hoạt chung và sân BBQ.", "Family room with shared lounge and BBQ courtyard.");
        m.put("Villa 2 phòng ngủ nhìn sông, có bếp và sân vườn riêng.", "2-bedroom riverside villa with private kitchen and garden.");
        m.put("Căn villa cho nhóm gia đình, phòng khách rộng và khu BBQ ngoài trời.", "Family group villa with spacious lounge and outdoor BBQ lawn.");
        m.put("Villa cao cấp có hồ bơi riêng và sân ngắm núi đá vôi.", "Luxury private-pool villa facing limestone cliffs.");
        m.put("Phòng hướng phố biển, tiện nghi đầy đủ cho kỳ nghỉ ngắn.", "Coastal-street room fully equipped for short getaways.");
        m.put("Phòng có cửa sổ lớn nhìn vịnh, bao gồm bữa sáng buffet.", "Large bay-window room with buffet breakfast included.");
        m.put("Suite tầng cao nhìn vịnh Hạ Long, có phòng khách riêng.", "High-floor Ha Long Bay suite with separate living room.");
        m.put("Phòng riêng gần biển, có máy lạnh và phòng tắm riêng.", "Private near-beach room with air conditioning and ensuite bath.");
        m.put("Phòng ban công hướng biển, có ấm đun nước và bữa sáng.", "Sea-balcony room with electric kettle and breakfast included.");
        m.put("Phòng gia đình gần sân thượng, phù hợp nhóm 4 người.", "Family room near rooftop terrace for groups of 4.");
        m.put("Phòng hướng sông, có quạt và máy lạnh, phù hợp đi chợ nổi sáng sớm.", "Riverside room with fan & A/C, convenient for early floating-market boats.");
        m.put("Phòng nhìn vườn cây, bao gồm bữa sáng và xe đạp.", "Orchard-view room with breakfast and free bicycles.");
        m.put("Phòng gia đình có ban công rộng và khu ăn uống chung.", "Family room with spacious balcony and shared dining space.");
        m.put("Phòng tiêu chuẩn gần khu vui chơi, phù hợp khách đi cặp đôi.", "Standard room near entertainment zone, great for couples.");
        m.put("Phòng view khu phố lễ hội, có bữa sáng và minibar.", "Festival-street room with breakfast and minibar included.");
        m.put("Phòng gia đình rộng, thuận tiện di chuyển đến VinWonders.", "Spacious family room offering easy access to VinWonders.");
        m.put("Villa 2 phòng ngủ, sân vườn riêng và bếp đầy đủ.", "2-bedroom villa with private garden and full kitchen.");
        m.put("Villa rộng cho gia đình hoặc nhóm bạn, có khu BBQ ngoài trời.", "Spacious family & friends villa with outdoor BBQ area.");
        m.put("Villa cao cấp có hồ bơi riêng, phòng khách rộng và ban công.", "Luxury private-pool villa featuring expansive living area and balcony.");
        m.put("Phòng resort trong biệt thự cổ, nhìn vườn thông và có bữa sáng.", "Heritage-villa resort room overlooking pine trees with breakfast.");
        m.put("Phòng gia đình trong villa riêng, gần khu spa và hồ bơi.", "Family villa room close to spa and swimming pool.");
        m.put("Suite có phòng khách riêng, ban công nhìn rừng thông và bồn tắm nằm.", "Suite with private lounge, pine-forest balcony, and soaking tub.");
        m.put("Phòng hướng vườn, gần hồ Tuyền Lâm, bao gồm bữa sáng buffet.", "Garden room near Tuyen Lam Lake with buffet breakfast.");
        m.put("Suite nhìn hồ Tuyền Lâm, có ban công riêng và minibar.", "Tuyen Lam Lake suite with private balcony and minibar.");
        m.put("Phòng gia đình rộng, gần khu vui chơi trẻ em và nhà hàng.", "Spacious family room near kids' play area and dining.");
        m.put("Phòng hướng thung lũng, có bàn làm việc và bữa sáng.", "Valley-view room featuring work desk and breakfast.");
        m.put("Phòng premium nhìn sân golf, có bồn tắm nằm và minibar.", "Golf-view premium room with bathtub and minibar.");
        m.put("Suite rộng có phòng khách riêng, ban công nhìn rừng thông.", "Spacious suite with separate lounge and pine-forest balcony.");
        m.put("Phòng riêng nhìn vườn rau, có máy lạnh và bữa sáng.", "Private organic-garden room with A/C and breakfast.");
        m.put("Phòng riêng yên tĩnh, có cửa sổ nhìn sân vườn.", "Quiet private room overlooking serene garden.");
        m.put("Phòng có ban công, bữa sáng tại nhà và ấm đun nước.", "Balcony room with home-cooked breakfast and kettle.");
        m.put("Phòng gia đình có khu ăn uống chung và sân vườn riêng.", "Family room with shared dining area and private garden.");
        m.put("Căn villa cho gia đình lớn, có khu BBQ và phòng khách riêng.", "Large-family villa with BBQ courtyard and private living room.");
        m.put("Villa cao cấp nhìn thung lũng, có bồn tắm nằm và ban công.", "Luxury valley-view villa with soaking tub and private balcony.");
        m.put("Villa 2 phòng ngủ nhìn hồ, có bếp riêng và sân vườn.", "2-bedroom lakefront villa with full kitchen and garden.");
        m.put("Villa cho gia đình lớn, phòng khách rộng và sân BBQ.", "Large-family villa with airy lounge and BBQ lawn.");
        m.put("Villa cao cấp có hồ bơi riêng, ban công nhìn hồ Tuyền Lâm.", "Luxury private-pool villa overlooking Tuyen Lam Lake.");
        m.put("Phòng sạch sẽ, đầy đủ tiện nghi tại MyHome DiAn Hotel.", "Clean, well-appointed room at MyHome DiAn Hotel.");
        m.put("Phòng tiêu chuẩn đầy đủ tiện nghi gần Đ. Lương Định Của.", "Well-equipped standard room near Luong Dinh Cua Street.");
    }

    private static void putReviewsAndGalleryCaptions(Map<String, String> m) {
        // News / TravelPost category tags
        m.put("Cẩm nang", "Travel Guide");
        m.put("Địa điểm tham quan", "Attractions");
        m.put("Cần thiết", "Essentials");

        // Gallery captions (LATA & property defaults)
        m.put("LATA Hotel & Apartments - phòng ngủ", "LATA Hotel & Apartments - bedroom");
        m.put("LATA Hotel & Apartments - khu lounge", "LATA Hotel & Apartments - lounge area");
        m.put("LATA Hotel & Apartments - khu ăn uống", "LATA Hotel & Apartments - dining area");
        m.put("LATA Hotel & Apartments - bếp chung", "LATA Hotel & Apartments - shared kitchen");
        m.put("LATA Hotel & Apartments - phòng Standard King", "LATA Hotel & Apartments - Standard King Room");

        // Seeded guest reviews
        m.put("Phòng rất sạch sẽ, nhân viên nhiệt tình. View đẹp, gần trung tâm chợ đêm Đà Lạt. Phòng gia đình rộng rãi, rất phù hợp cho gia đình có trẻ nhỏ. Lần sau sẽ quay lại!",
                "Very clean rooms and attentive staff. Nice views and close to Da Lat Night Market. The family room is spacious and great for families with kids. Will stay again!");
        m.put("Homestay rất yên tĩnh, không gian thơ mộng giữa vườn hoa dã quỳ. Phòng áp mái có cửa sổ kính nhìn đồi thông rất lãng mạn. WiFi buổi tối hơi yếu nhưng nhìn chung rất đáng tiền.",
                "Peaceful homestay surrounded by blooming gardens. The skylight attic room overlooks scenic pine hills. Wi-Fi dipped slightly in the evening, yet overall great value.");
        m.put("Dùng voucher SUMMER10 rất hời! Phòng sạch sẽ, check-in nhanh, vị trí trung tâm Đà Lạt tiện lợi. Nhân viên lễ tân thân thiện và nhiệt tình hỗ trợ hành lý.",
                "Great deal with the SUMMER10 voucher! Clean room, quick check-in, convenient central Da Lat location. Reception staff were friendly and helped with our luggage.");
        m.put("Voucher LATA20 giảm được nhiều, phòng Deluxe rộng có ban công nhìn vườn đẹp. Bữa sáng ổn nhưng chưa đa dạng lắm. Nhìn chung rất đáng tiền, sẽ quay lại.",
                "Saved nicely with LATA20! The Deluxe room is spacious with a lovely garden balcony. Breakfast was decent though slightly limited, overall solid value and worth returning.");
        m.put("TravelMate Grand Hotel thật sự xứng đáng 5 sao! Spa tuyệt vời, nhà hàng fine dining ngon, phòng view thung lũng cực đẹp. Dịch vụ butler tận tâm, chắc chắn sẽ quay lại.",
                "TravelMate Grand Hotel truly earns 5 stars! Superb spa, great fine-dining restaurant, and breathtaking valley views. Attentive butler service — will definitely return.");
        m.put("The Anam Villa là thiên đường nghỉ dưỡng! Butler phục vụ tận tình, hồ bơi private sát biển, bữa sáng đặt tại phòng tuyệt hảo. Giá xứng đáng với đẳng cấp nhận được.",
                "The Anam Villa is pure holiday bliss! Attentive butler, oceanfront private pool, and seamless in-villa breakfast. Every penny matches its luxury standard.");
        m.put("Vinpearl Resort đẳng cấp! Bãi biển riêng tuyệt đẹp, hồ bơi lớn, phòng view biển thoáng mát. Dịch vụ chuyên nghiệp, bữa sáng buffet phong phú. Sẽ quay lại vào dịp khác!",
                "Top-notch Vinpearl Resort! Gorgeous private beach, sprawling pool, breezy sea-view rooms, attentive team, and abundant buffet breakfast. Would visit again!");
        m.put("Homestay Mộc Nhiên yên tĩnh và thơ mộng, không gian xanh mướt giữa núi đồi Đà Lạt. Chủ nhà rất thân thiện, gợi ý nhiều địa điểm hay. WiFi ổn định hơn lần trước!",
                "Moc Nhien Homestay is quiet, green, and serene among Da Lat's hills. Warm hosts shared great local tips, and Wi-Fi stability has noticeably improved.");
        m.put("Furama Resort Đà Nẵng là kỳ nghỉ tuyệt vời nhất! Phòng rộng có ban công nhìn thẳng ra biển Mỹ Khê. Spa tuyệt vời, nhà hàng phục vụ tận tình. Chắc chắn sẽ quay lại!",
                "Furama Resort Da Nang gave us an unforgettable vacation! Spacious room directly facing My Khe Beach, serene spa, and thoughtful dining service.");
        m.put("Kỳ nghỉ thứ hai tại Vinpearl, lần này dùng voucher VNT100K. Phòng Deluxe tiện nghi đầy đủ. Bãi biển đẹp nhưng khá đông vào cuối tuần. Nhìn chung rất đáng tiền.",
                "Second stay at Vinpearl using VNT100K. Deluxe room had everything we needed. Weekend beach crowds picked up, yet overall still wonderful value.");
        m.put("Tulip Hotel 2 Dalat tuy 3 sao nhưng chất lượng vượt mong đợi! Phòng Standard sạch sẽ thoải mái, view đồi thông Đà Lạt buổi sáng rất đẹp. Nhân viên thân thiện, check-in nhanh chóng. Giá rất phải chăng cho vị trí trung tâm gần hồ Xuân Hương. Chắc chắn sẽ quay lại!",
                "Though 3 stars, Tulip Hotel 2 Dalat exceeded expectations! Crisp Standard rooms, lovely morning pine-hill views, fast check-in, and unbeatable central value near Xuan Huong Lake.");
        m.put("Khách sạn phong cách Châu Âu cổ điển rất duyên dáng. Phòng Superior có ban công nhìn hồ Xuân Hương tuyệt đẹp vào buổi sáng. Bữa sáng buffet ổn, WiFi ổn định. Giá xứng đáng với chất lượng, phù hợp cho cặp đôi.",
                "Charming classic European-style hotel. Our Superior balcony looked over Xuan Huong Lake each morning. Good breakfast buffet, reliable Wi-Fi, great pick for couples.");
        m.put("Trải nghiệm đỉnh cao giữa rừng Bà Nà! Bungalow gỗ tự nhiên ấm áp, sàn kính ngắm rừng về đêm cực kỳ ảo diệu. Không khí trong lành, yên tĩnh tuyệt đối. Gần cáp treo và các điểm tham quan nổi tiếng. Đáng từng đồng tiền bỏ ra!",
                "Unforgettable stay in the Ba Na forest! Warm natural timber bungalow with mystical glass forest-floor views at night, crisp mountain air, and easy cable-car access.");
        m.put("Villa giữa rừng Bà Nà rất thơ mộng và độc đáo. Sân hiên có bếp BBQ cùng nhóm bạn rất vui vẻ. Phòng hơi nhỏ hơn ảnh nhưng trang thiết bị đầy đủ và sạch sẽ. Nhân viên nhiệt tình, đồ ăn ngon. Sẽ giới thiệu cho bạn bè!",
                "Distinctive forest villa retreat with a fun outdoor BBQ patio. Bedrooms felt slightly cozier than photos, yet spotlessly clean with great food and staff.");
        m.put("Hoa Lư Riverside Homestay là viên ngọc ẩn của Hội An! Nhà cổ 3 gian mái ngói bên sông Thu Bồn, buổi sáng ăn bánh mì do chủ nhà tự làm ngon tuyệt. Được mượn xe đạp miễn phí đi phố cổ chỉ 5 phút. Chủ nhà hiếu khách và nhiệt tình tư vấn địa điểm!",
                "Hoa Lu Riverside Homestay is a hidden gem in Hoi An! Traditional tiled house along the Thu Bon River, delicious homemade banh mi breakfast, and free 5-minute bike rides to the Old Town.");
        m.put("Homestay truyền thống đậm chất Hội An! Phòng Deluxe nhà tắm riêng sạch sẽ, cửa sổ nhìn vườn xanh mát. Bữa sáng phở và bánh mì tự làm siêu ngon. Vị trí đi bộ ra phố cổ 5 phút. Một trải nghiệm đáng nhớ khác biệt hoàn toàn với khách sạn thông thường!",
                "Authentic Hoi An heritage homestay! Clean ensuite Deluxe garden room, delicious homemade pho and banh mi breakfast, and a 5-minute walk to the Old Town.");
        m.put("Phòng Beachfront Pool Villa tại Anam là trải nghiệm không thể quên! Hồ bơi tràn ra biển, butler phục vụ 24/7, bữa sáng đặt tại phòng hoàn hảo. Không gian riêng tư tuyệt đối, thích hợp cho tuần trăng mật hoặc nghỉ dưỡng cao cấp.",
                "The Beachfront Pool Villa at Anam was unforgettable! Oceanfront infinity pool, round-the-clock butler, flawless in-villa breakfast, and complete privacy.");
        m.put("Treetop Suite Bà Nà quả thật độc đáo — ban công 360° nhìn toàn rừng thông cực ảo. Dùng voucher ANAM15 được giảm tốt. Bồn tắm jacuzzi ngoài trời về đêm tuyệt vời. Chỉ hơi tiếc dịch vụ ăn uống tại chỗ còn ít lựa chọn.",
                "The Ba Na Treetop Suite is extraordinary with 360° pine canopy views and an outdoor night jacuzzi. Dining variety on-site was slightly limited, but ANAM15 made it great value.");
        m.put("Phòng gia đình nhà Hoa Lư cực kỳ thoải mái cho cả nhà! Ban công nhìn sông Thu Bồn thơ mộng, trẻ con rất thích. Chủ nhà nhiệt tình dẫn đi phố cổ và chỉ hàng ăn ngon. Bánh mì tự làm buổi sáng ngon nhất Hội An!",
                "Hoa Lu's family room comfortably hosted all of us! Kids loved the Thu Bon River balcony, helpful host tips, and the tastiest morning banh mi in Hoi An.");
        m.put("Phòng Gia Đình Mộc Nhiên có sân thượng nhìn vườn dã quỳ cực lãng mạn! Dùng voucher HOALUU50K tiết kiệm được 50K. Lò sưởi củi buổi tối ấm áp, không khí Đà Lạt trong lành, bữa sáng thơm ngon. Sẽ quay lại mùa dã quỳ nở!",
                "Our Moc Nhien Family Room featured a romantic sunflower terrace, cozy evening fireplace, crisp Da Lat breeze, tasty breakfast, and extra savings with HOALUU50K.");
        m.put("Khách sạn ổn nhưng chưa đáp ứng kỳ vọng. Phòng Family hơi tối và nhỏ hơn ảnh chụp. Bữa sáng đơn điệu, chủ yếu là bánh mì và trứng chiên. Vị trí gần hồ Xuân Hương là điểm cộng duy nhất đáng kể. Nhân viên thân thiện nhưng quy trình check-in khá chậm so với mức giá phải trả.",
                "Decent stay overall, though slightly short of expectations. Family room felt smaller and dimmer than pictured and breakfast was simple, though the lakeside location was convenient.");
        m.put("Phòng VIP Panorama thực tế không đẹp như quảng cáo — ban công hẹp, view bị che bởi tòa nhà bên cạnh. WiFi yếu vào giờ cao điểm buổi tối. Điều hoà có tiếng ồn lớn, khó ngủ. Giá cả chưa tương xứng với chất lượng nhận được, cần cải thiện nhiều hơn.",
                "The VIP Panorama room felt narrower than expected with a partially obstructed view, noticeable A/C hum, and slower evening Wi-Fi; rooms need upkeep for the price.");
        m.put("Không gian nhà gỗ Đà Lạt đẹp mắt nhưng tiện nghi còn hạn chế. Nước nóng hay bị yếu, cửa sổ không kín gió nên lạnh vào ban đêm. Chủ nhà thân thiện nhưng ít có mặt để hỗ trợ. Bữa sáng ngon nhưng phần ăn nhỏ. Cần đầu tư thêm vào cơ sở vật chất để xứng với giá.",
                "Scenic wooden cabin ambiance, though amenities need tuning — water pressure fluctuated and drafts entered overnight. Friendly hosts and tasty modest breakfast.");
        m.put("Khách sạn sạch, vị trí thuận tiện để hôm sau đi Sa Pa. Phòng gia đình rộng và nhân viên hỗ trợ gửi hành lý rất nhanh.",
                "Clean hotel with convenient transit access for heading up to Sa Pa. Spacious family room and quick luggage storage.");
        m.put("Homestay yên tĩnh, bữa sáng địa phương ngon. Ban công nhìn thung lũng đúng như mô tả.",
                "Quiet homestay with tasty local breakfast. The valley-facing balcony matched every photo.");
        m.put("Phòng suite rộng, nằm gần phố cổ Đồng Văn nên đi bộ buổi tối rất tiện. Nước nóng ổn định.",
                "Spacious suite within an easy evening stroll of Dong Van Old Quarter, with reliable hot water.");
        m.put("View núi rất đẹp, chủ nhà thân thiện và hỗ trợ đặt thuyền Nho Quế. Gia đình tôi rất hài lòng.",
                "Stunning mountain views and thoughtful hosts who helped arrange our Nho Que boat trip. Our whole family was delighted.");
        m.put("Bungalow sạch, ngắm ruộng bậc thang từ ban công. Đường vào hơi quanh co nhưng đáng trải nghiệm.",
                "Spotless bungalow overlooking sculpted rice terraces. The winding approach road is completely worth the scenery.");
        m.put("Khu khoáng nóng sạch, phòng gia đình rộng, trẻ con rất thích hồ bơi. Nhà hàng phục vụ nhanh.",
                "Clean mineral hot springs, spacious family rooms, kids loved the pool, and prompt restaurant service.");
        m.put("Vị trí gần đồi chè, phòng có ban công thoáng. Bữa sáng đơn giản nhưng vừa miệng.",
                "Close to the tea hills with an airy balcony. Simple yet satisfying breakfast.");
        m.put("Farmstay có sân rộng, khu BBQ tiện cho gia đình. Chủ nhà chuẩn bị xe đạp miễn phí.",
                "Spacious farmstay lawn with handy BBQ facilities and complimentary bicycles ready from the host.");
        m.put("Villa ven sông đẹp, bếp đầy đủ, không gian riêng tư. Rất hợp chuyến nghỉ ngắn ở Ninh Bình.",
                "Scenic riverside villa with full kitchen and privacy — ideal for a short Ninh Binh escape.");
        m.put("Suite nhìn vịnh đẹp, gần bến du thuyền. Gia đình di chuyển đi tour Hạ Long rất thuận tiện.",
                "Beautiful bay-view suite right near the cruise pier, making our Ha Long boat tour super effortless.");
        m.put("Homestay gần biển, phòng có ban công và máy lạnh tốt. Cuối tuần hơi đông nhưng đáng tiền.",
                "Beach-close homestay with balcony and brisk A/C. Slightly busier on weekends but great value.");
        m.put("Chủ nhà chuẩn bị thuyền đi chợ nổi đúng giờ, phòng gia đình sạch và thoáng.",
                "Host had the floating-market boat ready right on time, and the family room was clean and breezy.");
        m.put("Phòng gần khu vui chơi nên rất tiện cho trẻ nhỏ. Buổi tối hơi náo nhiệt nhưng dịch vụ tốt.",
                "Convenient steps from the theme park for kids. Evenings get lively, accompanied by warm service.");
        m.put("Villa riêng tư, sân BBQ đẹp, đi đồi cát rất gần. Phù hợp cặp đôi hoặc nhóm nhỏ.",
                "Private villa with lovely BBQ yard near the sand dunes — ideal for couples or small groups.");
        m.put("Phòng gia đình đủ rộng, có khu sinh hoạt chung. Bữa sáng nóng và chủ nhà nhiệt tình.",
                "Roomy family suite with common lounge, warm breakfast, and welcoming hosts.");
        m.put("Phòng deluxe sạch, nhìn vịnh đẹp. Nhân viên lễ tân hỗ trợ check-in nhanh.",
                "Clean Deluxe bay-view room with speedy front-desk check-in.");
        m.put("Phòng tiêu chuẩn gọn, phù hợp công tác. Vị trí trung tâm giúp đi lại thuận tiện.",
                "Tidy standard room suited for business trips, centrally located for effortless transit.");
    }
}
