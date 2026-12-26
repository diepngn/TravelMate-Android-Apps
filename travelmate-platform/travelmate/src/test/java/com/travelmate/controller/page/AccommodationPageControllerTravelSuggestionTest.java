package com.travelmate.controller.page;

import com.travelmate.entity.Accommodation;
import com.travelmate.entity.Room;
import com.travelmate.entity.RoomImage;
import com.travelmate.entity.TravelPost;
import com.travelmate.entity.enums.ApprovalStatus;
import com.travelmate.entity.enums.PropertyType;
import com.travelmate.repository.BookingRepository;
import com.travelmate.repository.TravelPostRepository;
import com.travelmate.service.AccommodationService;
import com.travelmate.service.AvailabilityService;
import com.travelmate.service.ReviewService;
import com.travelmate.service.RoomImageService;
import com.travelmate.service.TravelPostService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.ui.ExtendedModelMap;
import org.springframework.ui.Model;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AccommodationPageControllerTravelSuggestionTest {

    @Mock
    private AccommodationService accommodationService;

    @Mock
    private ReviewService reviewService;

    @Mock
    private BookingRepository bookingRepository;

    @Mock
    private AvailabilityService availabilityService;

    @Mock
    private TravelPostRepository travelPostRepository;

    @Mock
    private RoomImageService roomImageService;

    private AccommodationPageController controller;

    @BeforeEach
    void setUp() {
        TravelPostService travelPostService = new TravelPostService(travelPostRepository);
        lenient().when(accommodationService.filterAccommodationsServingGuests(
                anyList(), anyInt(), anyInt(), anyInt()))
                .thenAnswer(inv -> inv.getArgument(0));
        controller = new AccommodationPageController(
                accommodationService,
                reviewService,
                bookingRepository,
                availabilityService,
                travelPostService,
                roomImageService
        );
    }

    @Test
    void accommodationsPageAddsTravelPostsForDestinationKeyword() {
        List<Accommodation> hotels = List.of(accommodation(1L, "LATA Hotel & Apartments", "Đà Lạt", PropertyType.HOTEL));
        List<TravelPost> daLatPosts = List.of(post("8 trải nghiệm nên thử khi đến Đà Lạt", "Đà Lạt", "da-lat"));
        when(accommodationService.searchByType(PropertyType.HOTEL, "da lat")).thenReturn(hotels);
        when(availabilityService.checkAvailabilityForAccommodation(
                hotels.get(0), LocalDate.parse("2026-05-18"), LocalDate.parse("2026-05-19")))
                .thenReturn(List.of());
        when(travelPostRepository.findByDestinationSlugInAndStatusOrderByCreatedAtDesc(
                Set.of("da-lat"), TravelPost.Status.VISIBLE)).thenReturn(daLatPosts);

        Model model = new ExtendedModelMap();
        String view = controller.listHotels("HOTEL", "da lat", "2026-05-18", "2026-05-19",
                2, 0, 1, model);

        assertThat(view).isEqualTo("user/hotels");
        assertThat(model.getAttribute("travelPosts")).isEqualTo(daLatPosts);
        assertThat(model.getAttribute("travelDestSlug")).isEqualTo("da-lat");
        assertThat(model.getAttribute("travelDestLabel")).isEqualTo("Đà Lạt");
        assertThat(model.getAttribute("showTravelSuggestSection")).isEqualTo(true);
        assertThat(model.getAttribute("hasTravelPosts")).isEqualTo(true);
        assertThat(model.getAttribute("keyword")).isEqualTo("da lat");
        assertThat(model.getAttribute("checkIn")).isEqualTo("2026-05-18");
        assertThat(model.getAttribute("checkOut")).isEqualTo("2026-05-19");
        assertThat(model.getAttribute("checkInDisplay")).isEqualTo("18/05/2026");
        assertThat(model.getAttribute("checkOutDisplay")).isEqualTo("19/05/2026");
    }

    @Test
    void accommodationsPageFallsBackToAccommodationCityWhenKeywordIsHotelName() {
        List<Accommodation> hotels = List.of(accommodation(2L, "Tulip Hotel 2 Dalat", "Đà Lạt", PropertyType.HOTEL));
        List<TravelPost> daLatPosts = List.of(post("Cẩm nang du lịch Đà Lạt", "Đà Lạt", "da-lat"));
        when(accommodationService.searchByType(PropertyType.HOTEL, "Tulip Hotel")).thenReturn(hotels);
        when(travelPostRepository.findByDestinationSlugInAndStatusOrderByCreatedAtDesc(
                Set.of("tulip-hotel"), TravelPost.Status.VISIBLE)).thenReturn(List.of());
        when(travelPostRepository.findByDestinationSlugInAndStatusOrderByCreatedAtDesc(
                Set.of("da-lat"), TravelPost.Status.VISIBLE)).thenReturn(daLatPosts);

        Model model = new ExtendedModelMap();
        controller.listHotels("HOTEL", "Tulip Hotel", "", "", 2, 0, 1, model);

        assertThat(model.getAttribute("travelPosts")).isEqualTo(daLatPosts);
        assertThat(model.getAttribute("travelKeyword")).isEqualTo("Đà Lạt");
        assertThat(model.getAttribute("travelDestSlug")).isEqualTo("da-lat");
        assertThat(model.getAttribute("travelDestLabel")).isEqualTo("Đà Lạt");
        assertThat(model.getAttribute("showTravelSuggestSection")).isEqualTo(true);
    }

    @Test
    void accommodationsPageDefaultsBlankKeywordToDaLat() {
        List<TravelPost> daLatPosts = List.of(post("Đà Lạt cuối tuần", "Đà Lạt", "da-lat"));
        when(accommodationService.searchByType(PropertyType.HOTEL, "Đà Lạt")).thenReturn(List.of());
        when(travelPostRepository.findByDestinationSlugInAndStatusOrderByCreatedAtDesc(
                Set.of("da-lat"), TravelPost.Status.VISIBLE)).thenReturn(daLatPosts);

        Model model = new ExtendedModelMap();
        controller.listHotels("HOTEL", "", "", "", 2, 0, 1, model);

        assertThat(model.getAttribute("keyword")).isEqualTo("Đà Lạt");
        assertThat(model.getAttribute("keywordDisplay")).isEqualTo("Đà Lạt");
        assertThat(model.getAttribute("travelPosts")).isEqualTo(daLatPosts);
        assertThat(model.getAttribute("travelDestSlug")).isEqualTo("da-lat");
        assertThat(model.getAttribute("travelDestLabel")).isEqualTo("Đà Lạt");
        assertThat(model.getAttribute("showTravelSuggestSection")).isEqualTo(true);
        assertThat(model.getAttribute("hasTravelPosts")).isEqualTo(true);
    }

    @Test
    void accommodationsPageReturnsEmptyTravelPostsWithoutCrashingWhenDestinationHasNoPosts() {
        List<Accommodation> hotels = List.of(accommodation(99L, "Binh Duong Demo Hotel", "Bình Dương", PropertyType.HOTEL));
        when(accommodationService.searchByType(PropertyType.HOTEL, "binh duong")).thenReturn(hotels);
        when(travelPostRepository.findByDestinationSlugInAndStatusOrderByCreatedAtDesc(
                Set.of("binh-duong"), TravelPost.Status.VISIBLE)).thenReturn(List.of());

        Model model = new ExtendedModelMap();
        String view = controller.listHotels("HOTEL", "binh duong", "", "", 2, 0, 1, model);

        assertThat(view).isEqualTo("user/hotels");
        assertThat(model.getAttribute("travelPosts")).isEqualTo(List.of());
        assertThat(model.getAttribute("travelKeyword")).isEqualTo("Bình Dương");
        assertThat(model.getAttribute("travelDestLabel")).isEqualTo("Bình Dương");
        assertThat(model.getAttribute("showTravelSuggestSection")).isEqualTo(true);
        assertThat(model.getAttribute("hasTravelPosts")).isEqualTo(false);
        verify(travelPostRepository).findByDestinationSlugInAndStatusOrderByCreatedAtDesc(
                Set.of("binh-duong"), TravelPost.Status.VISIBLE);
    }

    @ParameterizedTest
    @CsvSource({
            "VILLA,nha trang,Nha Trang,nha-trang",
            "HOMESTAY,hoi an,Hội An,hoi-an",
            "RESORT,phu quoc,Phú Quốc,phu-quoc"
    })
    void travelSuggestionsAndUploadedRoomGalleryDependOnDestinationNotAccommodationType(
            String type, String keyword, String destinationLabel, String destinationSlug) {
        PropertyType propertyType = PropertyType.valueOf(type);
        List<Accommodation> accommodations = List.of(accommodation(10L, "Demo " + type, destinationLabel, propertyType));
        List<TravelPost> posts = List.of(post("Gợi ý " + destinationLabel, destinationLabel, destinationSlug));
        when(accommodationService.searchByType(propertyType, keyword)).thenReturn(accommodations);
        when(travelPostRepository.findByDestinationSlugInAndStatusOrderByCreatedAtDesc(
                Set.of(destinationSlug), TravelPost.Status.VISIBLE)).thenReturn(posts);

        Model model = new ExtendedModelMap();
        controller.listHotels(type, keyword, "", "", 2, 0, 1, model);

        assertThat(model.getAttribute("currentType")).isEqualTo(type);
        assertThat(model.getAttribute("travelPosts")).isEqualTo(posts);
        assertThat(model.getAttribute("travelDestLabel")).isEqualTo(destinationLabel);
        assertThat(model.getAttribute("travelDestSlug")).isEqualTo(destinationSlug);

        Room room = new Room();
        room.setId(77L);
        room.setRoomName("Phòng ảnh thật");
        room.setImageUrl("/uploads/legacy-room.jpg");
        room.setAvailableQuantity(2);
        RoomImage uploadedImage = new RoomImage();
        uploadedImage.setImageUrl("/uploads/official-room.webp");
        uploadedImage.setCaption("Ảnh đã duyệt");
        RoomImage uploadedImage2 = new RoomImage();
        uploadedImage2.setImageUrl("/uploads/official-room-2.jpg");
        uploadedImage2.setCaption("Ảnh đã duyệt 2");
        RoomImage uploadedImage3 = new RoomImage();
        uploadedImage3.setImageUrl("/uploads/official-room-3.png");
        uploadedImage3.setCaption("Ảnh đã duyệt 3");
        when(accommodationService.getById(10L)).thenReturn(Optional.of(accommodations.get(0)));
        when(accommodationService.getAvailableRooms(accommodations.get(0))).thenReturn(List.of(room));
        when(accommodationService.getAllApprovedRooms(accommodations.get(0))).thenReturn(List.of(room));
        List<RoomImage> uploadedImages = List.of(uploadedImage, uploadedImage2, uploadedImage3);
        when(roomImageService.getImagesForRooms(List.of(room))).thenReturn(Map.of(room.getId(), uploadedImages));
        when(reviewService.getReviewsByAccommodation(accommodations.get(0))).thenReturn(List.of());
        when(bookingRepository.findByAccommodationAndBookingStatusIn(
                org.mockito.ArgumentMatchers.eq(accommodations.get(0)),
                org.mockito.ArgumentMatchers.anyList())).thenReturn(List.of());
        when(travelPostRepository.findTop3ByDestinationSlugInAndStatusOrderByCreatedAtDesc(
                Set.of(destinationSlug), TravelPost.Status.VISIBLE)).thenReturn(List.of());

        Model detailModel = new ExtendedModelMap();
        assertThat(controller.hotelDetail(10L, "", "", 2, 0, 1, detailModel)).isEqualTo("user/hotel-detail");
        @SuppressWarnings("unchecked")
        List<Map<String, String>> gallery = (List<Map<String, String>>) detailModel.getAttribute("galleryImages");
        assertThat(gallery)
                .extracting(image -> image.get("src"))
                .containsExactly("/uploads/official-room.webp", "/uploads/official-room-2.jpg",
                        "/uploads/official-room-3.png")
                .doesNotContain("/uploads/legacy-room.jpg", "/media/accommodations/demo/resort.jpg");
        assertThat(detailModel.getAttribute("roomImagesMap")).isEqualTo(Map.of(room.getId(), uploadedImages));
    }

    @Test
    void listingCardUsesOnlyUploadedRoomImagesWhenTheyExist() {
        Accommodation hotel = accommodation(49L, "Dz Hoàng", "Bến Tre", PropertyType.HOTEL);
        Room room = new Room();
        room.setId(129L);
        room.setRoomName("phòng vip");
        room.setImageUrl("/uploads/legacy-room.jpg");
        List<RoomImage> uploadedImages = List.of(
                roomImage("/uploads/rooms/ben-tre-1.jpg", "Ảnh phòng 1"),
                roomImage("/uploads/rooms/ben-tre-2.jpg", "Ảnh phòng 2"),
                roomImage("/uploads/rooms/ben-tre-3.png", "Ảnh phòng 3")
        );
        when(accommodationService.searchByType(PropertyType.HOTEL, "Bến Tre")).thenReturn(List.of(hotel));
        when(accommodationService.getAllApprovedRooms(hotel)).thenReturn(List.of(room));
        when(roomImageService.getImagesForRooms(List.of(room)))
                .thenReturn(Map.of(room.getId(), uploadedImages));
        when(travelPostRepository.findByDestinationSlugInAndStatusOrderByCreatedAtDesc(
                Set.of("ben-tre"), TravelPost.Status.VISIBLE)).thenReturn(List.of());

        Model model = new ExtendedModelMap();
        controller.listHotels("HOTEL", "Bến Tre", "", "", 2, 0, 1, model);

        @SuppressWarnings("unchecked")
        Map<Long, Map<String, String>> mainImages =
                (Map<Long, Map<String, String>>) model.getAttribute("cardMainImageByAccommodationId");
        @SuppressWarnings("unchecked")
        Map<Long, List<Map<String, String>>> sideImages =
                (Map<Long, List<Map<String, String>>>) model.getAttribute("cardSideImagesByAccommodationId");

        assertThat(mainImages.get(49L).get("src")).isEqualTo("/uploads/rooms/ben-tre-1.jpg");
        assertThat(sideImages.get(49L))
                .extracting(image -> image.get("src"))
                .containsExactly("/uploads/rooms/ben-tre-2.jpg", "/uploads/rooms/ben-tre-3.png")
                .doesNotContain("/uploads/legacy-room.jpg", "/media/accommodations/demo/resort.jpg");
    }

    private static RoomImage roomImage(String imageUrl, String caption) {
        RoomImage image = new RoomImage();
        image.setImageUrl(imageUrl);
        image.setCaption(caption);
        return image;
    }

    private static Accommodation accommodation(Long id, String name, String city, PropertyType propertyType) {
        Accommodation accommodation = new Accommodation();
        accommodation.setId(id);
        accommodation.setName(name);
        accommodation.setCity(city);
        accommodation.setPropertyType(propertyType);
        accommodation.setApprovalStatus(ApprovalStatus.APPROVED);
        accommodation.setStarRating(4);
        accommodation.setRating(4.4);
        accommodation.setReviewCount(100);
        accommodation.setThumbnailUrl("/media/accommodations/demo/resort.jpg");
        return accommodation;
    }

    private static TravelPost post(String title, String destination, String destinationSlug) {
        TravelPost post = new TravelPost();
        post.setTitle(title);
        post.setDestination(destination);
        post.setDestinationSlug(destinationSlug);
        post.setSummary("Tóm tắt demo cho bài viết du lịch.");
        post.setSourceName("Vietnam.travel");
        post.setSourceUrl("https://vietnam.travel/places-to-go/central-vietnam/dalat");
        post.setCategory(TravelPost.Category.GUIDE);
        post.setStatus(TravelPost.Status.VISIBLE);
        return post;
    }
}
