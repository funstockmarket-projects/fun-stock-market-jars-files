package modeling.dailyStockTradingBucket.entities;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "track_stock_price_action")
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class TrackStockPriceAction {

    @Column(name = "stock_price_action_uuid", unique = true, nullable = false, length = 36)
    private String stockPriceActionUUID;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "price_action_id", nullable = false)
    private Long priceActionID;

    @Column(name = "stock_id", nullable = false)
    private Long stockId;

    @Column(name = "stock_name", length = 255)
    private String stockName;

    @Column(name = "current_price", precision = 15, scale = 2)
    private BigDecimal currentPrice;

    @Column(name = "opening_price", precision = 15, scale = 4)
    private BigDecimal openingPrice;

    @Column(name = "closing_price", precision = 15, scale = 4)
    private BigDecimal closingPrice;

    @Column(name = "trading_date")
    private LocalDateTime tradingDate;

    @Column(name = "trading_day")
    private String tradingDay;

    @Column(name = "updated_date_time")
    private LocalDateTime updatedDateTime;

    @Column(name = "update_day")
    private String updateDay;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "stock_id", referencedColumnName = "stock_id", insertable = false, updatable = false)
    private FsmStocksBucket fsmStocksBucket;
}