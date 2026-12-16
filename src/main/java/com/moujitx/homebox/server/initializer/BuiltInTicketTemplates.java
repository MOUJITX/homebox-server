package com.moujitx.homebox.server.initializer;

/**
 * Built-in declarative ticket templates seeded on startup.
 * Layout coordinates (x, y, w, h) are percentages (0-100) relative to the card container,
 * and font sizes scale proportionally with {@code baseWidth}.
 */
public final class BuiltInTicketTemplates {

    public static final String KEY_TRAIN_BLUE = "train-blue";
    public static final String KEY_TRAIN_RED = "train-red";
    public static final String KEY_TRAIN_WHITE = "train-white";
    public static final String KEY_FLIGHT_DEFAULT = "flight-default";

    private BuiltInTicketTemplates() {
    }

    public static String trainBlueLayout() {
        return buildClassicTrainLayout("#cce6f8", "#e8f5fc", "#93c5e6", "#d93829", "#1d4ed8", "#111827");
    }

    public static String trainRedLayout() {
        return buildClassicTrainLayout("#f9d6d3", "#fdeceb", "#e6a4a0", "#b91c1c", "#991b1b", "#1f2937");
    }

    private static String buildClassicTrainLayout(
            String gradFrom,
            String gradTo,
            String borderColor,
            String redNumColor,
            String accentColor,
            String textColor) {
        return """
                {
                  "version": 1,
                  "baseWidth": 400,
                  "background": {
                    "type": "gradient",
                    "color": "%s",
                    "gradientFrom": "%s",
                    "gradientTo": "%s",
                    "gradientAngle": 180,
                    "borderColor": "%s",
                    "borderRadius": 10
                  },
                  "customFields": [],
                  "elements": [
                    {"id":"top-band","type":"rect","label":"顶部装饰条","x":0,"y":0,"w":100,"h":4,"backgroundColor":"%s","borderRadius":0},
                    {"id":"red-no","type":"text","label":"票面红码","x":4,"y":5.5,"w":42,"h":8,"binding":"{{extra.ticketRedNumber}}","fontSize":13,"fontWeight":"bold","color":"%s","align":"left"},
                    {"id":"check-gate","type":"text","label":"检票口","x":54,"y":5.5,"w":42,"h":8,"binding":"检票:{{extra.checking}}","fontSize":11,"fontWeight":"semibold","color":"%s","align":"right"},
                    {"id":"dep-station","type":"text","label":"出发站","x":4,"y":15,"w":34,"h":13,"binding":"{{departurePlace}}站","fontSize":22,"fontWeight":"bold","color":"%s","align":"center"},
                    {"id":"train-no","type":"text","label":"车次","x":38,"y":13.5,"w":24,"h":11,"binding":"{{carrierNumber|upper}}","fontSize":18,"fontWeight":"bold","color":"%s","align":"center"},
                    {"id":"train-arrow","type":"arrow","label":"方向箭头","x":39,"y":24.5,"w":22,"h":3,"color":"%s"},
                    {"id":"arr-station","type":"text","label":"到达站","x":62,"y":15,"w":34,"h":13,"binding":"{{arrivalPlace}}站","fontSize":22,"fontWeight":"bold","color":"%s","align":"center"},
                    {"id":"dep-en","type":"text","label":"出发站拼音","x":4,"y":29,"w":34,"h":7,"binding":"{{departureCode|cap}}","fontSize":11,"fontWeight":"normal","color":"#4b5563","align":"center"},
                    {"id":"arr-en","type":"text","label":"到达站拼音","x":62,"y":29,"w":34,"h":7,"binding":"{{arrivalCode|cap}}","fontSize":11,"fontWeight":"normal","color":"#4b5563","align":"center"},
                    {"id":"dep-date","type":"text","label":"出发时间","x":4,"y":38.5,"w":56,"h":8.5,"binding":"{{departureTime|yyyy年MM月dd日 HH:mm}}开","fontSize":12.5,"fontWeight":"semibold","color":"%s","align":"left"},
                    {"id":"seat-no","type":"text","label":"车厢座位","x":60,"y":38.5,"w":36,"h":8.5,"binding":"{{seatNumber}}","fontSize":12.5,"fontWeight":"bold","color":"%s","align":"right"},
                    {"id":"price","type":"text","label":"票价","x":4,"y":48,"w":34,"h":9,"binding":"￥{{price|money}}元","fontSize":14,"fontWeight":"bold","color":"%s","align":"left"},
                    {"id":"marks","type":"badges","label":"票面标识","x":38,"y":48,"w":26,"h":9,"binding":"{{extra.marks}}","fontSize":10,"color":"%s","borderColor":"%s"},
                    {"id":"seat-class","type":"text","label":"席别","x":66,"y":48,"w":30,"h":9,"binding":"{{seatClass}}","fontSize":13,"fontWeight":"semibold","color":"%s","align":"right"},
                    {"id":"card-info","type":"text","label":"乘车提示","x":4,"y":58,"w":70,"h":11,"binding":"{{extra.cardInfo}}","fontSize":10,"fontWeight":"normal","color":"#374151","align":"left","maxLines":2},
                    {"id":"passenger","type":"text","label":"乘车人","x":4,"y":70,"w":70,"h":8,"binding":"{{passengerIdNo|mask}} {{passengerName}}","fontSize":11.5,"fontWeight":"semibold","color":"%s","align":"left"},
                    {"id":"card-tip","type":"text","label":"底部温馨提示","x":4,"y":79,"w":70,"h":11,"binding":"{{extra.cardTip}}","fontSize":9,"fontWeight":"normal","color":"#4b5563","align":"left","maxLines":2},
                    {"id":"qr","type":"qrcode","label":"二维码","x":76,"y":60,"w":20,"h":30,"binding":"{{extra.qrCode}}","color":"#111827"},
                    {"id":"black-no","type":"text","label":"票面黑码","x":4,"y":91,"w":92,"h":7,"binding":"{{ticketNumber}}","fontSize":9.5,"fontWeight":"normal","color":"#374151","align":"left"}
                  ]
                }
                """.formatted(
                gradFrom, gradFrom, gradTo, borderColor,
                accentColor,
                redNumColor,
                textColor,
                textColor,
                textColor,
                textColor,
                textColor,
                textColor,
                textColor,
                textColor,
                accentColor, accentColor,
                textColor,
                textColor
        );
    }

    /**
     * Vertical thermal-paper itinerary notice ("行程信息提示单").
     */
    public static String trainWhiteLayout() {
        return """
                {
                  "version": 1,
                  "baseWidth": 300,
                  "background": {
                    "type": "solid",
                    "color": "#ffffff",
                    "borderColor": "#d1d5db",
                    "borderRadius": 6
                  },
                  "customFields": [],
                  "elements": [
                    {"id":"title","type":"text","label":"单据标题","x":6,"y":3.5,"w":88,"h":6,"binding":"行程信息提示","fontSize":18,"fontWeight":"bold","color":"#111827","align":"center"},
                    {"id":"subtitle","type":"text","label":"副标题","x":6,"y":9,"w":88,"h":3.5,"binding":"仅供乘车参考，不作报销凭证","fontSize":9.5,"fontWeight":"normal","color":"#6b7280","align":"center"},
                    {"id":"div-1","type":"divider","label":"分隔线1","x":6,"y":13.5,"w":88,"h":0.5,"color":"#9ca3af","dashed":true,"orientation":"horizontal"},
                    {"id":"check-gate","type":"text","label":"检票口","x":6,"y":15.5,"w":88,"h":5.5,"binding":"检票口：{{extra.checking}}","fontSize":15,"fontWeight":"bold","color":"#111827","align":"center"},
                    {"id":"div-2","type":"divider","label":"分隔线2","x":6,"y":22,"w":88,"h":0.5,"color":"#d1d5db","dashed":true,"orientation":"horizontal"},
                    {"id":"dep-station","type":"text","label":"出发站","x":6,"y":24.5,"w":38,"h":6,"binding":"{{departurePlace}}站","fontSize":17,"fontWeight":"bold","color":"#111827","align":"center"},
                    {"id":"train-no","type":"text","label":"车次","x":44,"y":24,"w":12,"h":4,"binding":"{{carrierNumber|upper}}","fontSize":11,"fontWeight":"bold","color":"#111827","align":"center"},
                    {"id":"train-arrow","type":"arrow","label":"方向箭头","x":44,"y":28,"w":12,"h":1.8,"color":"#111827"},
                    {"id":"arr-station","type":"text","label":"到达站","x":56,"y":24.5,"w":38,"h":6,"binding":"{{arrivalPlace}}站","fontSize":17,"fontWeight":"bold","color":"#111827","align":"center"},
                    {"id":"dep-date","type":"text","label":"发车日期","x":6,"y":33,"w":88,"h":4.5,"binding":"开点：{{departureTime|yyyy年MM月dd日 HH:mm}}","fontSize":12,"fontWeight":"semibold","color":"#111827","align":"left"},
                    {"id":"seat","type":"text","label":"座位席别","x":6,"y":38.5,"w":88,"h":5,"binding":"席位：{{seatNumber}}  {{seatClass}}","fontSize":13,"fontWeight":"bold","color":"#111827","align":"left"},
                    {"id":"price","type":"text","label":"票价","x":6,"y":44.5,"w":88,"h":4.2,"binding":"票价：￥{{price|money}}元","fontSize":12,"fontWeight":"normal","color":"#1f2937","align":"left"},
                    {"id":"div-3","type":"divider","label":"分隔线3","x":6,"y":50,"w":88,"h":0.5,"color":"#d1d5db","dashed":true,"orientation":"horizontal"},
                    {"id":"passenger-name","type":"text","label":"乘车人","x":6,"y":52,"w":88,"h":4.2,"binding":"乘车人：{{passengerName}}","fontSize":12,"fontWeight":"semibold","color":"#111827","align":"left"},
                    {"id":"passenger-id","type":"text","label":"证件号","x":6,"y":56.8,"w":88,"h":4,"binding":"证件号：{{passengerIdNo|mask}}","fontSize":11,"fontWeight":"normal","color":"#374151","align":"left"},
                    {"id":"ticket-no","type":"text","label":"电子客票号","x":6,"y":61.5,"w":88,"h":4,"binding":"票号：{{ticketNumber}}","fontSize":10,"fontWeight":"normal","color":"#4b5563","align":"left"},
                    {"id":"qr","type":"qrcode","label":"二维码","x":32,"y":68,"w":36,"h":18.5,"binding":"{{extra.qrCode}}","color":"#111827"},
                    {"id":"div-4","type":"divider","label":"分隔线4","x":6,"y":88.5,"w":88,"h":0.5,"color":"#d1d5db","dashed":true,"orientation":"horizontal"},
                    {"id":"tip","type":"text","label":"底部提示","x":6,"y":90.5,"w":88,"h":7,"binding":"{{extra.cardTip}}","fontSize":9.5,"fontWeight":"normal","color":"#6b7280","align":"center","maxLines":2}
                  ]
                }
                """;
    }

    /**
     * Standard horizontal boarding pass with tear-off stub.
     */
    public static String flightDefaultLayout() {
        return """
                {
                  "version": 1,
                  "baseWidth": 600,
                  "background": {
                    "type": "solid",
                    "color": "#ffffff",
                    "borderColor": "#cbd5e1",
                    "borderRadius": 12
                  },
                  "customFields": [],
                  "elements": [
                    {"id":"header-bar","type":"rect","label":"顶部航司色带","x":0,"y":0,"w":100,"h":20,"backgroundColor":"#1e3a8a","borderRadius":0},
                    {"id":"airline-name","type":"text","label":"航空公司","x":3,"y":4.5,"w":42,"h":11,"binding":"{{carrierName}}","fontSize":16,"fontWeight":"bold","color":"#ffffff","align":"left"},
                    {"id":"bp-title","type":"text","label":"登机牌标题","x":45,"y":5.5,"w":24,"h":9,"binding":"BOARDING PASS","fontSize":11,"fontWeight":"semibold","color":"#dbeafe","align":"right"},
                    {"id":"stub-title","type":"text","label":"副券标题","x":74,"y":5.5,"w":23,"h":9,"binding":"{{carrierNumber|upper}}","fontSize":13,"fontWeight":"bold","color":"#ffffff","align":"right"},
                    {"id":"tear-line","type":"divider","label":"副券撕票虚线","x":71.5,"y":20,"w":0.5,"h":80,"color":"#94a3b8","dashed":true,"orientation":"vertical"},
                    {"id":"dep-code","type":"text","label":"出发三字码","x":3,"y":24,"w":20,"h":16,"binding":"{{departureCode|upper}}","fontSize":28,"fontWeight":"bold","color":"#0f172a","align":"left"},
                    {"id":"flight-arrow","type":"arrow","label":"航线箭头","x":24,"y":31,"w":11,"h":4,"color":"#1e3a8a"},
                    {"id":"arr-code","type":"text","label":"到达三字码","x":36,"y":24,"w":20,"h":16,"binding":"{{arrivalCode|upper}}","fontSize":28,"fontWeight":"bold","color":"#0f172a","align":"left"},
                    {"id":"dep-city","type":"text","label":"出发城市","x":3,"y":40,"w":24,"h":8,"binding":"{{departurePlace}}","fontSize":11,"fontWeight":"normal","color":"#475569","align":"left"},
                    {"id":"arr-city","type":"text","label":"到达城市","x":36,"y":40,"w":24,"h":8,"binding":"{{arrivalPlace}}","fontSize":11,"fontWeight":"normal","color":"#475569","align":"left"},
                    {"id":"flight-no-lbl","type":"text","label":"航班号标签","x":56,"y":24,"w":14,"h":6,"binding":"FLIGHT","fontSize":8.5,"fontWeight":"semibold","color":"#64748b","align":"right"},
                    {"id":"flight-no","type":"text","label":"航班号","x":54,"y":30,"w":16,"h":11,"binding":"{{carrierNumber|upper}}","fontSize":15,"fontWeight":"bold","color":"#1e3a8a","align":"right"},
                    {"id":"pax-lbl","type":"text","label":"旅客标签","x":3,"y":52,"w":24,"h":6,"binding":"PASSENGER","fontSize":8.5,"fontWeight":"semibold","color":"#64748b","align":"left"},
                    {"id":"pax-name","type":"text","label":"旅客姓名","x":3,"y":58,"w":24,"h":10,"binding":"{{passengerName}}","fontSize":14,"fontWeight":"bold","color":"#0f172a","align":"left"},
                    {"id":"date-lbl","type":"text","label":"日期标签","x":28,"y":52,"w":15,"h":6,"binding":"DATE","fontSize":8.5,"fontWeight":"semibold","color":"#64748b","align":"left"},
                    {"id":"date-val","type":"text","label":"日期","x":28,"y":58,"w":15,"h":10,"binding":"{{departureTime|yyyy-MM-dd}}","fontSize":12,"fontWeight":"bold","color":"#0f172a","align":"left"},
                    {"id":"gate-lbl","type":"text","label":"登机口标签","x":44,"y":52,"w":12,"h":6,"binding":"GATE","fontSize":8.5,"fontWeight":"semibold","color":"#64748b","align":"left"},
                    {"id":"gate-val","type":"text","label":"登机口","x":44,"y":58,"w":12,"h":10,"binding":"{{extra.boardingGate}}","fontSize":14,"fontWeight":"bold","color":"#dc2626","align":"left"},
                    {"id":"seat-lbl","type":"text","label":"座位标签","x":57,"y":52,"w":13,"h":6,"binding":"SEAT","fontSize":8.5,"fontWeight":"semibold","color":"#64748b","align":"left"},
                    {"id":"seat-val","type":"text","label":"座位","x":57,"y":58,"w":13,"h":10,"binding":"{{seatNumber}}","fontSize":14,"fontWeight":"bold","color":"#0f172a","align":"left"},
                    {"id":"boarding-time","type":"text","label":"登机时间","x":3,"y":71,"w":28,"h":7,"binding":"BOARDING {{extra.boardingTime}}  {{extra.terminal}}","fontSize":10,"fontWeight":"semibold","color":"#334155","align":"left"},
                    {"id":"cabin-seq","type":"text","label":"舱位与序号","x":32,"y":71,"w":38,"h":7,"binding":"{{seatClass}}  SEQ {{extra.boardingSeq}}","fontSize":10,"fontWeight":"semibold","color":"#334155","align":"right"},
                    {"id":"barcode","type":"barcode","label":"条形码","x":3,"y":80,"w":66,"h":16,"binding":"{{extra.barcode}}","color":"#0f172a"},
                    {"id":"stub-route","type":"text","label":"副券航线","x":74,"y":24,"w":23,"h":10,"binding":"{{departureCode|upper}} → {{arrivalCode|upper}}","fontSize":13,"fontWeight":"bold","color":"#0f172a","align":"left"},
                    {"id":"stub-pax","type":"text","label":"副券旅客","x":74,"y":35,"w":23,"h":8,"binding":"{{passengerName}}","fontSize":11,"fontWeight":"semibold","color":"#334155","align":"left"},
                    {"id":"stub-seat","type":"text","label":"副券座位登机口","x":74,"y":44,"w":23,"h":9,"binding":"SEAT {{seatNumber}} · GATE {{extra.boardingGate}}","fontSize":10,"fontWeight":"bold","color":"#1e3a8a","align":"left"},
                    {"id":"stub-date","type":"text","label":"副券日期时间","x":74,"y":54,"w":23,"h":8,"binding":"{{departureTime|MM-dd HH:mm}}","fontSize":10,"fontWeight":"normal","color":"#475569","align":"left"},
                    {"id":"stub-qr","type":"qrcode","label":"副券二维码","x":79,"y":65,"w":14,"h":30,"binding":"{{extra.barcode}}","color":"#0f172a"}
                  ]
                }
                """;
    }
}
