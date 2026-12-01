Feature: API security (Module 8)
  Every request goes through the API gateway and carries a JWT of Keycloak.
  ADMIN may read, upload and delete. USER may only read (GET).
  Without a valid token nothing works at all.

  Scenario Outline: A request without a token is rejected with 401
    When I send "<method>" "<path>" without a token
    Then the API answers 401
    And the error body has the code "401"

    Examples:
      | method | path                     |
      | GET    | /resources/1             |
      | POST   | /resources               |
      | DELETE | /resources?id=1          |
      | GET    | /songs/1                 |
      | POST   | /songs                   |
      | DELETE | /songs?id=1              |
      | GET    | /storages                |
      | POST   | /storages                |
      | DELETE | /storages?id=1           |

  Scenario Outline: A request with an invalid token is rejected with 401
    When I send "<method>" "<path>" with an invalid token
    Then the API answers 401

    Examples:
      | method | path        |
      | GET    | /songs/1    |
      | POST   | /resources  |

  Scenario Outline: USER can not modify data: 403
    When the user "user" sends "<method>" "<path>"
    Then the API answers 403
    And the error body has the code "403"

    Examples:
      | method | path                     |
      | POST   | /resources               |
      | DELETE | /resources?id=1          |
      | POST   | /songs                   |
      | DELETE | /songs?id=1              |
      | POST   | /storages                |
      | DELETE | /storages?id=1           |

  Scenario Outline: USER can read: the request is allowed, the id just does not exist
    When the user "user" sends "GET" "<path>"
    Then the API answers 404

    Examples:
      | path                  |
      | /resources/999999999  |
      | /songs/999999999      |

  Scenario: USER can read the list of storages
    When the user "user" sends "GET" "/storages"
    Then the API answers 200

  Scenario: USER can not delete an uploaded resource, it stays available
    Given an MP3 uploaded by the user "admin"
    When the user "user" deletes this resource
    Then the API answers 403
    And the user "user" can still download this resource

  Scenario: ADMIN can upload and delete
    Given an MP3 uploaded by the user "admin"
    When the user "admin" deletes this resource
    Then the API answers 200
