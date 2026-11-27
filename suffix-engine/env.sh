# Sourced by the wrapper scripts: points Gradle at a JDK 21.
# Override by setting JAVA_HOME_21.
JAVA_HOME="${JAVA_HOME_21:-$(ls -d "$HOME"/.local/share/ekle-toolchain/jdk-21* 2>/dev/null | head -1)}"
export JAVA_HOME
