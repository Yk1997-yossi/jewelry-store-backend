package com.kriger.jewelrystorebackend.errors;

public class CouponErrors {
    public static final String INVALID_COUPON_ID = "מזהה הקופון אינו תקין.";
    public static final String INVALID_COUPON_CODE = "יש להזין קוד קופון באורך של עד 50 תווים.";
    public static final String INVALID_COUPON_DISCOUNT_TYPE = "סוג ההנחה אינו תקין.";
    public static final String INVALID_COUPON_DISCOUNT_VALUE = "ערך ההנחה אינו תקין.";
    public static final String INVALID_COUPON_DATES = "תאריך סיום הקופון חייב להיות אחרי תאריך ההתחלה.";
    public static final String COUPON_NOT_FOUND = "הקופון לא נמצא.";
    public static final String COUPON_CODE_ALREADY_EXISTS = "כבר קיים קופון עם הקוד הזה.";
    public static final String COUPON_INACTIVE = "הקופון אינו פעיל.";
    public static final String COUPON_NOT_STARTED = "הקופון עדיין לא נכנס לתוקף.";
    public static final String COUPON_EXPIRED = "תוקף הקופון פג.";
    public static final String COUPON_FETCH_FAILED = "לא ניתן לטעון את רשימת הקופונים.";
    public static final String COUPON_ADD_FAILED = "לא ניתן להוסיף את הקופון.";
    public static final String COUPON_UPDATE_FAILED = "לא ניתן לעדכן את הקופון.";
}