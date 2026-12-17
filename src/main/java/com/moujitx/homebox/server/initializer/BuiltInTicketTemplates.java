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
        return """
                {
                  "version": 1,
                  "baseWidth": 400,
                  "background": {
                    "type": "gradient",
                    "color": "#e4f4fa",
                    "gradientFrom": "#d4edf7",
                    "gradientTo": "#eef8fc",
                    "gradientAngle": 180,
                    "borderColor": "#93c5d8",
                    "borderRadius": 12
                  },
                  "customFields": [],
                  "elements": [
                    {"id":"bottom-strip","type":"rect","label":"底部蓝条","x":0,"y":88.5,"w":100,"h":11.5,"backgroundColor":"#bedfe9","borderRadius":0},
                    {"id":"red-no","type":"text","label":"票面红码","x":6.5,"y":4.5,"w":42,"h":9.5,"binding":"{{extra.ticketRedNumber|upper}}","fontSize":18,"fontWeight":"bold","fontFamily":"mono","color":"#d63358","align":"left"},
                    {"id":"check-gate","type":"text","label":"检票口","x":54,"y":5.5,"w":40,"h":8,"binding":"检票:{{extra.checking}}","fontSize":12,"fontWeight":"semibold","fontFamily":"serif","color":"#1f2937","align":"right"},
                    {"id":"dep-station","type":"text","label":"出发站","x":4.5,"y":13.5,"w":34,"h":13,"binding":"{{departurePlace}}站","fontSize":21,"fontWeight":"bold","fontFamily":"serif","color":"#1f2937","align":"center"},
                    {"id":"train-no","type":"text","label":"车次","x":38.5,"y":13.5,"w":21,"h":10.5,"binding":"{{carrierNumber|upper}}","fontSize":19,"fontWeight":"bold","fontFamily":"mono","color":"#1f2937","align":"center"},
                    {"id":"train-arrow","type":"arrow","label":"方向箭头","x":39.5,"y":23.2,"w":18.5,"h":2.5,"color":"#1f2937"},
                    {"id":"arr-station","type":"text","label":"到达站","x":59.5,"y":13.5,"w":36,"h":13,"binding":"{{arrivalPlace}}站","fontSize":21,"fontWeight":"bold","fontFamily":"serif","color":"#1f2937","align":"center"},
                    {"id":"dep-en","type":"text","label":"出发站拼音","x":4.5,"y":25,"w":34,"h":7,"binding":"{{departureCode|cap}}","fontSize":12,"fontWeight":"normal","fontFamily":"serif","color":"#262626","align":"center"},
                    {"id":"arr-en","type":"text","label":"到达站拼音","x":59.5,"y":25,"w":36,"h":7,"binding":"{{arrivalCode|cap}}","fontSize":12,"fontWeight":"normal","fontFamily":"serif","color":"#262626","align":"center"},
                    {"id":"dep-date","type":"text","label":"出发时间","x":5.5,"y":32,"w":54,"h":8.5,"binding":"{{departureTime|yyyy年MM月dd日 HH:mm}}开","fontSize":13,"fontWeight":"semibold","fontFamily":"serif","color":"#1f2937","align":"left"},
                    {"id":"seat-no","type":"text","label":"车厢座位","x":59.5,"y":32,"w":35,"h":8.5,"binding":"{{seatNumber}}","fontSize":13.5,"fontWeight":"semibold","fontFamily":"serif","color":"#1f2937","align":"center"},
                    {"id":"price","type":"text","label":"票价","x":5.5,"y":40.5,"w":32,"h":8.5,"binding":"￥{{price|money}}元","fontSize":14.5,"fontWeight":"semibold","fontFamily":"serif","color":"#1f2937","align":"left"},
                    {"id":"marks","type":"badges","label":"票面标识","x":37.5,"y":40.5,"w":22,"h":8.5,"binding":"{{extra.marks}}","fontSize":10,"color":"#1d4ed8","borderColor":"#1d4ed8"},
                    {"id":"seat-class","type":"text","label":"席别","x":59.5,"y":40.5,"w":35,"h":8.5,"binding":"{{seatClass}}","fontSize":13.5,"fontWeight":"normal","fontFamily":"serif","color":"#1f2937","align":"center"},
                    {"id":"card-info","type":"text","label":"乘车提示","x":5.5,"y":53,"w":65,"h":10,"binding":"{{extra.cardInfo}}","fontSize":11.5,"fontWeight":"normal","fontFamily":"serif","color":"#262626","align":"left","maxLines":2},
                    {"id":"passenger","type":"text","label":"乘车人","x":5.5,"y":63,"w":67,"h":8.5,"binding":"{{passengerIdNo|mask}} {{passengerName}}","fontSize":13,"fontWeight":"semibold","fontFamily":"serif","color":"#1f2937","align":"left"},
                    {"id":"card-tip","type":"text","label":"底部温馨提示","x":9.5,"y":72,"w":58,"h":14,"binding":"{{extra.cardTip}}","fontSize":10,"fontWeight":"normal","fontFamily":"serif","color":"#262626","align":"center","maxLines":2,"borderStyle":"dashed","borderWidth":1,"borderColor":"#4b5563","borderDashArray":"6 3","padding":3},
                    {"id":"qr","type":"qrcode","label":"二维码","x":73.5,"y":60,"w":17.5,"h":27.8,"binding":"{{extra.qrCode||extra.ticketRedNumber||ticketNumber}}","color":"#1f2937"},
                    {"id":"black-no","type":"text","label":"票面黑码","x":5.5,"y":90,"w":70,"h":8.5,"binding":"{{extra.ticketBlackNumber||ticketNumber}}","fontSize":11.5,"fontWeight":"normal","fontFamily":"mono","color":"#262626","align":"left"}
                  ]
                }
                """;
    }

    public static String trainRedLayout() {
        return """
                {
                  "version": 1,
                  "baseWidth": 400,
                  "background": {
                    "type": "gradient",
                    "color": "#f9d6d3",
                    "gradientFrom": "#f9d6d3",
                    "gradientTo": "#fdeceb",
                    "gradientAngle": 180,
                    "borderColor": "#e6a4a0",
                    "borderRadius": 2
                  },
                  "customFields": [],
                  "elements": [
                    {"id":"red-no","type":"text","label":"票面红码","x":8,"y":8.5,"w":42,"h":9,"binding":"{{extra.ticketRedNumber|upper}}","fontSize":18,"fontWeight":"bold","fontFamily":"mono","color":"#dc2626","align":"left"},
                    {"id":"check-gate","type":"text","label":"检票口","x":54,"y":9,"w":39,"h":8,"binding":"检票:{{extra.checking}}","fontSize":12,"fontWeight":"semibold","fontFamily":"serif","color":"#1f2937","align":"right"},
                    {"id":"dep-station","type":"text","label":"出发站","x":6.5,"y":17.5,"w":33,"h":12.5,"binding":"{{departurePlace}}站","fontSize":21,"fontWeight":"bold","fontFamily":"serif","color":"#1f2937","align":"center"},
                    {"id":"train-no","type":"text","label":"车次","x":39.5,"y":17.5,"w":20,"h":10,"binding":"{{carrierNumber|upper}}","fontSize":18.5,"fontWeight":"bold","fontFamily":"serif","color":"#1f2937","align":"center"},
                    {"id":"train-arrow","type":"arrow","label":"方向箭头","x":40.5,"y":27,"w":18,"h":2.5,"color":"#1f2937"},
                    {"id":"arr-station","type":"text","label":"到达站","x":59.5,"y":17.5,"w":34,"h":12.5,"binding":"{{arrivalPlace}}站","fontSize":21,"fontWeight":"bold","fontFamily":"serif","color":"#1f2937","align":"center"},
                    {"id":"dep-en","type":"text","label":"出发站拼音","x":6.5,"y":28,"w":33,"h":6.5,"binding":"{{departureCode|cap}}","fontSize":11.5,"fontWeight":"normal","fontFamily":"serif","color":"#262626","align":"center"},
                    {"id":"arr-en","type":"text","label":"到达站拼音","x":59.5,"y":28,"w":34,"h":6.5,"binding":"{{arrivalCode|cap}}","fontSize":11.5,"fontWeight":"normal","fontFamily":"serif","color":"#262626","align":"center"},
                    {"id":"dep-date","type":"text","label":"出发时间","x":6.5,"y":34.5,"w":53,"h":8,"binding":"{{departureTime|yyyy年MM月dd日 HH:mm}}开","fontSize":13,"fontWeight":"semibold","fontFamily":"serif","color":"#1f2937","align":"left"},
                    {"id":"seat-no","type":"text","label":"车厢座位","x":59.5,"y":34.5,"w":34,"h":8,"binding":"{{seatNumber}}","fontSize":13,"fontWeight":"semibold","fontFamily":"serif","color":"#1f2937","align":"center"},
                    {"id":"price","type":"text","label":"票价","x":6.5,"y":42.5,"w":31,"h":8,"binding":"￥{{price|money}}元","fontSize":14,"fontWeight":"semibold","fontFamily":"serif","color":"#1f2937","align":"left"},
                    {"id":"marks","type":"badges","label":"票面标识","x":37.5,"y":42.5,"w":22,"h":8,"binding":"{{extra.marks}}","fontSize":10,"color":"#991b1b","borderColor":"#991b1b"},
                    {"id":"seat-class","type":"text","label":"席别","x":59.5,"y":42.5,"w":34,"h":8,"binding":"{{seatClass}}","fontSize":13,"fontWeight":"normal","fontFamily":"serif","color":"#1f2937","align":"center"},
                    {"id":"card-info","type":"text","label":"乘车提示","x":6.5,"y":54,"w":62,"h":9.5,"binding":"{{extra.cardInfo}}","fontSize":11.5,"fontWeight":"normal","fontFamily":"serif","color":"#262626","align":"left","maxLines":2},
                    {"id":"passenger","type":"text","label":"乘车人","x":6.5,"y":63,"w":63,"h":8,"binding":"{{passengerIdNo|mask}} {{passengerName}}","fontSize":12.5,"fontWeight":"semibold","fontFamily":"serif","color":"#1f2937","align":"left"},
                    {"id":"card-tip","type":"text","label":"底部温馨提示","x":10.5,"y":71,"w":57,"h":13,"binding":"{{extra.cardTip}}","fontSize":10,"fontWeight":"normal","fontFamily":"serif","color":"#262626","align":"center","maxLines":2,"borderStyle":"dashed","borderWidth":1,"borderColor":"#374151","borderDashArray":"9 4","padding":3},
                    {"id":"qr","type":"qrcode","label":"二维码","x":71,"y":59,"w":21.5,"h":33.5,"binding":"{{extra.qrCode||extra.ticketRedNumber||ticketNumber}}","color":"#1f2937"},
                    {"id":"black-no","type":"text","label":"票面黑码","x":7,"y":85.5,"w":62,"h":7.5,"binding":"{{extra.ticketBlackNumber||ticketNumber}}","fontSize":11,"fontWeight":"normal","fontFamily":"mono","color":"#262626","align":"left"}
                  ]
                }
                """;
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
                    "color": "#fafafa",
                    "borderColor": "#d1d5db",
                    "borderRadius": 4
                  },
                  "customFields": [],
                  "elements": [
                    {"id":"cr-header","type":"text","label":"中国铁路标志","x":5,"y":4.5,"w":76,"h":4,"binding":"中国铁路 China Railway","fontSize":13,"fontWeight":"bold","fontFamily":"sans","color":"#1f2937","align":"left"},
                    {"id":"title","type":"text","label":"单据标题","x":5,"y":9.2,"w":90,"h":4.6,"binding":"行程信息提示","fontSize":20,"fontWeight":"bold","fontFamily":"serif","color":"#111827","align":"center"},
                    {"id":"subtitle","type":"text","label":"英文副标题","x":5,"y":13.6,"w":90,"h":3,"binding":"Trip Information Reminders","fontSize":12.5,"fontWeight":"normal","fontFamily":"serif","color":"#374151","align":"center"},
                    {"id":"div-top","type":"divider","label":"顶部分隔线","x":5,"y":17.2,"w":90,"h":0.3,"color":"#9ca3af","dashed":true,"orientation":"horizontal"},
                    {"id":"dep-time","type":"text","label":"开车时间","x":5,"y":18.6,"w":90,"h":4,"binding":"开车时间：{{departureTime|yyyy年MM月dd日}}  {{departureTime|HH:mm}}","fontSize":13.5,"fontWeight":"semibold","fontFamily":"serif","color":"#111827","align":"left"},
                    {"id":"dep-station","type":"text","label":"出发站","x":5,"y":23.6,"w":34,"h":4.2,"binding":"{{departurePlace}}站","fontSize":18,"fontWeight":"bold","fontFamily":"serif","color":"#111827","align":"center"},
                    {"id":"dep-pinyin","type":"text","label":"出发站拼音","x":5,"y":27.8,"w":34,"h":2.8,"binding":"{{departureCode|cap}}","fontSize":10.5,"fontWeight":"normal","fontFamily":"serif","color":"#374151","align":"center"},
                    {"id":"train-no","type":"text","label":"车次","x":39,"y":24.0,"w":22,"h":3.4,"binding":"{{carrierNumber|upper}}","fontSize":13.5,"fontWeight":"semibold","fontFamily":"serif","color":"#111827","align":"center"},
                    {"id":"train-line","type":"divider","label":"车次下划线","x":41,"y":27.4,"w":18,"h":0.3,"color":"#4b5563","dashed":false,"orientation":"horizontal"},
                    {"id":"arr-station","type":"text","label":"到达站","x":61,"y":23.6,"w":34,"h":4.2,"binding":"{{arrivalPlace}}站","fontSize":18,"fontWeight":"bold","fontFamily":"serif","color":"#111827","align":"center"},
                    {"id":"arr-pinyin","type":"text","label":"到达站拼音","x":61,"y":27.8,"w":34,"h":2.8,"binding":"{{arrivalCode|cap}}","fontSize":10.5,"fontWeight":"normal","fontFamily":"serif","color":"#374151","align":"center"},
                    {"id":"seat-no","type":"text","label":"车厢座位","x":5,"y":31.8,"w":30,"h":4.2,"binding":"{{seatNumber}}","fontSize":16.5,"fontWeight":"bold","fontFamily":"serif","color":"#111827","align":"left"},
                    {"id":"seat-class","type":"text","label":"席别","x":36,"y":32.8,"w":26,"h":3,"binding":"{{seatClass}}","fontSize":12,"fontWeight":"normal","fontFamily":"serif","color":"#1f2937","align":"left"},
                    {"id":"marks","type":"badges","label":"票面标识","x":73,"y":32.6,"w":22,"h":3.2,"binding":"{{extra.marks}}","fontSize":9.5,"color":"#1f2937","align":"right"},
                    {"id":"limit-tip","type":"text","label":"限乘提示","x":5,"y":36.5,"w":58,"h":2.8,"binding":"限乘当日当次车","fontSize":11,"fontWeight":"normal","fontFamily":"serif","color":"#1f2937","align":"left"},
                    {"id":"check-gate","type":"text","label":"检票口","x":63,"y":36.5,"w":32,"h":2.8,"binding":"检票:{{extra.checking}}","fontSize":11,"fontWeight":"semibold","fontFamily":"serif","color":"#1f2937","align":"right"},
                    {"id":"passenger-name","type":"text","label":"乘车人","x":5,"y":39.5,"w":90,"h":2.8,"binding":"{{passengerName}}","fontSize":11.5,"fontWeight":"normal","fontFamily":"serif","color":"#111827","align":"left"},
                    {"id":"passenger-id","type":"text","label":"证件号","x":5,"y":42.5,"w":90,"h":2.8,"binding":"{{passengerIdNo|mask}} 居民身份证","fontSize":10.5,"fontWeight":"normal","fontFamily":"mono","color":"#1f2937","align":"left"},
                    {"id":"ticket-no","type":"text","label":"电子票号","x":5,"y":45.5,"w":90,"h":2.8,"binding":"电子票号：{{ticketNumber}}","fontSize":10,"fontWeight":"normal","fontFamily":"mono","color":"#1f2937","align":"left"},
                    {"id":"order-no","type":"text","label":"订单号","x":5,"y":50.2,"w":53,"h":3,"binding":"订单号：{{extra.orderNo||extra.ticketRedNumber}}","fontSize":10,"fontWeight":"normal","fontFamily":"mono","color":"#1f2937","align":"left"},
                    {"id":"price","type":"text","label":"票价","x":58,"y":49.2,"w":37,"h":4.2,"binding":"票价：{{price|money}}元","fontSize":15,"fontWeight":"bold","fontFamily":"serif","color":"#111827","align":"right"},
                    {"id":"tips-title","type":"text","label":"温馨提示标题","x":5,"y":56.0,"w":44,"h":2.8,"binding":"温馨提示","fontSize":10.5,"fontWeight":"semibold","fontFamily":"serif","color":"#1f2937","align":"center"},
                    {"id":"tips-body","type":"text","label":"温馨提示正文","x":5,"y":58.8,"w":44,"h":22.0,"binding":"1.此凭条不可作为乘车凭证使用，请您持购票证件进站检票乘车。\\n2.行程结束或办理退票、改签后，可于180天内通过铁路12306开具电子发票。\\n3.欢迎扫码查阅乘车须知、下载铁路12306APP。","fontSize":9.2,"fontWeight":"normal","fontFamily":"serif","color":"#374151","align":"left","maxLines":14},
                    {"id":"qr","type":"qrcode","label":"二维码","x":52,"y":57.2,"w":43,"h":23.0,"binding":"{{extra.qrCode||extra.ticketRedNumber||ticketNumber}}","color":"#1f2937"},
                    {"id":"div-bottom","type":"divider","label":"底部分隔线","x":5,"y":83.2,"w":90,"h":0.3,"color":"#9ca3af","dashed":true,"orientation":"horizontal"},
                    {"id":"footer-wish","type":"text","label":"底部祝语","x":5,"y":84.5,"w":90,"h":3.5,"binding":"请按行程信息提示乘车，祝您旅途愉快！","fontSize":12,"fontWeight":"semibold","fontFamily":"serif","color":"#111827","align":"center"},
                    {"id":"issue-info","type":"text","label":"出单时间","x":5,"y":88.4,"w":90,"h":2.8,"binding":"出单：{{departureTime|yyyy-MM-dd HH:mm}}","fontSize":9.5,"fontWeight":"normal","fontFamily":"mono","color":"#4b5563","align":"center"}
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
