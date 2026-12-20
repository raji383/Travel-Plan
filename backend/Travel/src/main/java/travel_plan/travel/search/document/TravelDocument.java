package travel_plan.travel.search.document;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import org.springframework.data.annotation.Id;
import org.springframework.data.elasticsearch.annotations.Document;
import org.springframework.data.elasticsearch.annotations.Field;
import org.springframework.data.elasticsearch.annotations.FieldType;
import org.springframework.data.elasticsearch.annotations.InnerField;
import org.springframework.data.elasticsearch.annotations.MultiField;


import lombok.Data;


@Data
@Document(indexName = "travels", createIndex = false)
public class TravelDocument {

    @Id
    private UUID id;

    @MultiField(
            mainField = @Field(type = FieldType.Text),
            otherFields = @InnerField(suffix = "keyword", type = FieldType.Keyword))
    private String title;

    @Field(type = FieldType.Text)
    private String description;

    @Field(type = FieldType.Keyword)
    private String status;

    @Field(type = FieldType.Date, pattern = "uuuu-MM-dd")
    private LocalDate startDate;

    @Field(type = FieldType.Date, pattern = "uuuu-MM-dd")
    private LocalDate endDate;

    @Field(type = FieldType.Scaled_Float, scalingFactor = 100)
    private BigDecimal basePrice;

    @Field(type = FieldType.Scaled_Float, scalingFactor = 100)
    private BigDecimal discountPercent;

    @Field(type = FieldType.Scaled_Float, scalingFactor = 100)
    private BigDecimal finalPrice;

    @Field(type = FieldType.Keyword)
    private String currency;

    @Field(type = FieldType.Date)
    private Instant createdAt;

    @MultiField(
            mainField = @Field(type = FieldType.Text),
            otherFields = @InnerField(suffix = "keyword", type = FieldType.Keyword))
    private List<String> destinationCities;

    @MultiField(
            mainField = @Field(type = FieldType.Text),
            otherFields = @InnerField(suffix = "keyword", type = FieldType.Keyword))
    private List<String> destinationCountries;

    @Field(type = FieldType.Keyword)
    private List<UUID> destinationIds;

    @Field(type = FieldType.Keyword)
    private List<String> transportTypes;

    @MultiField(
            mainField = @Field(type = FieldType.Text),
            otherFields = @InnerField(suffix = "keyword", type = FieldType.Keyword))
    private List<String> transportOrigins;

    @MultiField(
            mainField = @Field(type = FieldType.Text),
            otherFields = @InnerField(suffix = "keyword", type = FieldType.Keyword))
    private List<String> transportDestinations;

    @Field(type = FieldType.Text)
    private List<String> activityNames;

    @Field(type = FieldType.Text)
    private List<String> activityDescriptions;

    @Field(type = FieldType.Text)
    private List<String> accommodationNames;

    @Field(type = FieldType.Text)
    private List<String> accommodationAddresses;
}
