package com.kriger.jewelrystorebackend.errors;

public class OrderErrors {
    public static final String ORDER_CART_EMPTY = "אין פריטים בעגלת הקניות.";
    public static final String INVALID_ORDER_ITEM = "אחד הפריטים בעגלה אינו תקין.";
    public static final String ORDER_PRODUCT_UNAVAILABLE = "אחד המוצרים בעגלה אינו זמין להזמנה.";
    public static final String ORDER_CREATE_FAILED = "לא ניתן ליצור את ההזמנה. ייתכן שהמלאי השתנה.";
    public static final String INVALID_ORDER_REQUEST_KEY = "מזהה ניסיון ההזמנה חסר או אינו תקין.";
    public static final String ORDER_REQUEST_KEY_CONFLICT = "מזהה ניסיון ההזמנה כבר שימש עם כתובת או קופון אחרים.";
    public static final String INVALID_ORDER_ID = "מזהה ההזמנה אינו תקין.";
    public static final String ORDER_CANCEL_FAILED = "לא ניתן לבטל את ההזמנה.";
    public static final String ORDER_NOT_FOUND = "ההזמנה לא נמצאה.";
    public static final String ORDER_READ_FAILED = "לא ניתן לטעון את ההזמנות.";
    public static final String ORDER_TOTAL_MUST_BE_POSITIVE = "סכום ההזמנה לאחר ההנחה חייב להיות גדול מאפס.";
}