package com.thousandlabs.eternalpose.shizuku;

interface IFileService {
    void destroy() = 16777114;
    String list(String path) = 1;
    boolean delete(String path) = 2;
    long size(String path) = 3;
    boolean rename(String from, String to) = 4;
    boolean copyTo(String from, String to) = 5;
}
