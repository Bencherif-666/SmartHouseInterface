#!/bin/bash
cd "$(dirname "$0")"

javac --module-path /home/bencherif/javafx-download/javafx-sdk-21.0.12/lib/ --add-modules javafx.controls SmartHouseApp.java

java --module-path /home/bencherif/javafx-download/javafx-sdk-21.0.12/lib/ --add-modules javafx.controls SmartHouseApp


read -p "Press Enter to close"
