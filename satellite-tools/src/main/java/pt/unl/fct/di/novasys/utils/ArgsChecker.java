package pt.unl.fct.di.novasys.utils;

public final class ArgsChecker {

    private ArgsChecker() {
    }

    public static boolean check(String[] args, int expectedNumber) {
        return args.length == expectedNumber;
    }
}