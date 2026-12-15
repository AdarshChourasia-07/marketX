#!/bin/bash
# Creates MarketX topics (and a .dlt dead-letter twin for each). Safe to run again.
B=kafka:29092
T=/opt/kafka/bin/kafka-topics.sh
mk() {
  $T --bootstrap-server $B --create --if-not-exists --topic "$1" --partitions "$2" --replication-factor 1
  $T --bootstrap-server $B --create --if-not-exists --topic "$1.dlt" --partitions 1 --replication-factor 1
}
mk mx.user.registered   3
mk mx.user.kyc-verified 3
mk mx.wallet.updated    3
mk mx.order.executed    6
mk mx.order.failed      3
mk mx.ipo.allotted      3
mk mx.ipo.listed        1
mk mx.market.closed     1
echo "Topics:"
$T --bootstrap-server $B --list
