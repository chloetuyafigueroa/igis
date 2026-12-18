package com.ileco1.igis;

public class NativeUtils {

    public String getMessage(String name) {
        return "Hello " + name + " from Android Java!";
    }

    public String getApiUrl() {
        return "http://172.21.102.53:8080";
    }

    public int addNumbers(int a, int b) {
        return a + b;
    }
}