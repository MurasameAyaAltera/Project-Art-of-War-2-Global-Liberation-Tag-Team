export JAVA_TOOL_OPTIONS="-XX:+IgnoreUnrecognizedVMOptions -XX:-UseBASE64Intrinsics"
JC() { java -m jdk.compiler/com.sun.tools.javac.Main "$@"; }
